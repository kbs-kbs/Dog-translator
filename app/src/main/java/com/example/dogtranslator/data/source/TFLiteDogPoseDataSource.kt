package com.example.dogtranslator.data.source

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.dogtranslator.model.Keypoints
import com.example.dogtranslator.model.Point
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

class TFLiteDogPoseDataSource(private val context: Context) {
    private var interpreter: Interpreter? = null
    private val modelInputWidth: Int = 640
    private val modelInputHeight: Int = 640
    private val modelOutputKeypointCount: Int = 24 // 24개 키포인트 (0-indexed)
    private val modelOutputChannels: Int = 2 // (x, y)

    init {
        loadModel()
    }

    private fun loadModel() {
        try {
            // assets 폴더에서 TFLite 모델 파일을 로드
            val modelByteBuffer: ByteBuffer = FileUtil.loadMappedFile(context, "best_float16.tflite")
            val options = Interpreter.Options()

            options.setNumThreads(4) // 멀티스레딩 설정 (성능 향상)
            interpreter = Interpreter(modelByteBuffer, options)
            Log.d("TFLiteDogPoseDataSource", "TFLite model loaded successfully.")

            // 모델의 입출력 형태를 확인하여 로그로 출력
            Log.d("TFLiteDogPoseDataSource", "Input tensor count: ${interpreter?.inputTensorCount}")
            Log.d("TFLiteDogPoseDataSource", "Output tensor count: ${interpreter?.outputTensorCount}")

            if (interpreter?.inputTensorCount == 0 || interpreter?.outputTensorCount == 0) {
                Log.e("TFLiteDogPoseDataSource", "Model has no input or output tensors.")
                return
            }

            val inputShape = interpreter?.getInputTensor(0)?.shape()
            if (inputShape != null && inputShape.size >= 4) { // 보통 (1, H, W, C)
                // 실제 모델의 입력 크기에 따라 modelInputWidth, modelInputHeight 업데이트 필요
                // 예: inputShape[1] = Height, inputShape[2] = Width
                // 현재 코드에서는 modelInputWidth, modelInputHeight가 고정값이지만,
                // 실제 모델 로드 후 inputShape를 보고 맞춰주는 것이 정확
                Log.d("TFLiteDogPoseDataSource", "Model Input Shape: ${inputShape.joinToString()}")
            }

            val outputShape = interpreter?.getOutputTensor(0)?.shape()
            if (outputShape != null && outputShape.size >= 3) { // (1, num_keypoints, channels)
                Log.d("TFLiteDogPoseDataSource", "Model Output Shape: ${outputShape.joinToString()}")
                // 출력 텐서의 두 번째 차원 (키포인트 개수) 확인하여 modelOutputKeypointCount 업데이트
                // 예: outputShape[1] = num_keypoints
            } else {
                Log.e("TFLiteDogPoseDataSource", "Unexpected output tensor shape: ${outputShape?.joinToString()}")
            }


        } catch (e: IOException) {
            Log.e("TFLiteDogPoseDataSource", "Error loading TFLite model: ${e.message}", e)
            interpreter = null
        }
    }

    // 이미지를 받아서 TFLite 모델로 추론하고 Keypoints 객체 반환
    fun processImageAndGetDogPose(bitmap: Bitmap): Keypoints? {
        if (interpreter == null) {
            Log.e("TFLiteDogPoseDataSource", "TFLite interpreter not initialized.")
            return null
        }

        // 1. 이미지 전처리
        val resizedBitmap = Bitmap.createScaledBitmap(bitmap, modelInputWidth, modelInputHeight, true)
        val tensorImage = TensorImage(DataType.FLOAT32) // 모델의 입력 타입에 따라 FLOAT32, UINT8 등 변경
        tensorImage.load(resizedBitmap)

        // 이미지 정규화 및 리사이징 (모델 입력 요구사항에 맞게)
        val imageProcessor = ImageProcessor.Builder()
            .add(ResizeOp(modelInputHeight, modelInputWidth, ResizeOp.ResizeMethod.BILINEAR))
            // 모델이 0~1로 정규화된 값을 기대한다면 추가:
            // .add(NormalizeOp(0f, 255f)) // 만약 입력 이미지가 0-255라면
            // 또는 .add(NormalizeOp(mean, std))
            .build()
        val processedImage = imageProcessor.process(tensorImage)

        // 2. 모델 추론을 위한 출력 버퍼 준비
        // 모델의 실제 출력 형태에 따라 TensorBuffer.create 또는 ByteBuffer 준비
        // 파이썬의 keypoints.xyn이 (N, 2) 형태의 Float Array 였다고 가정하여
        // 코틀린에서는 Array<FloatArray> (float[][]) 형태로 매핑할 수 있도록 ByteBuffer 준비
        val outputShape = interpreter?.getOutputTensor(0)?.shape() // 모델의 첫 번째 출력 텐서 모양 가져오기

        val outputBuffer: ByteBuffer // 모델 출력 형태에 맞게 선언
        val outputDataType: DataType = interpreter?.getOutputTensor(0)?.dataType() ?: DataType.FLOAT32 // 모델 출력 데이터 타입
        val outputNumBytes: Int = interpreter?.getOutputTensor(0)?.numBytes() ?: (modelOutputKeypointCount * modelOutputChannels * 4) // Float32는 4바이트

        // 출력이 (1, 18, 2)와 같은 형태라고 가정하고 FloatBuffer를 사용 (PyTorch 출력 형태와 유사)
        // Yolo 모델의 키포인트 출력은 보통 (1, N, K), 여기서 N은 객체 수, K는 키포인트 (x,y,c)
        // results[0].keypoints.xyn 이었으니, 특정 객체의 키포인트만 추출한다고 가정하자.
        // 그리고 그 모양이 (N_keypoints, 2)라고 가정하자.
        // 실제 TFLite 모델의 출력 텐서 Shape를 확인해서 이 부분을 정확히 맞춰야 합니다!
        // 예를 들어 (1, 18, 2) 라면 numKeypoints = 18, channels = 2
        val keypointsArraySize = modelOutputKeypointCount * modelOutputChannels
        outputBuffer = ByteBuffer.allocateDirect(keypointsArraySize * 4) // Float는 4바이트
        outputBuffer.order(ByteOrder.nativeOrder())


        // 3. 모델 실행 (추론)
        try {
            interpreter?.run(processedImage.buffer, outputBuffer) // 첫 번째 입력(이미지), 두 번째 출력(키포인트)
        } catch (e: Exception) {
            Log.e("TFLiteDogPoseDataSource", "Error running TFLite interpreter: ${e.message}", e)
            return null
        }

        // 4. 결과 파싱 및 Keypoints 객체로 변환
        outputBuffer.rewind() // 버퍼 읽기 시작 위치로 이동

        // 모델 출력 결과를 2차원 배열로 변환
        val outputKeypoints = Array(modelOutputKeypointCount) { FloatArray(modelOutputChannels) }
        for (i in 0 until modelOutputKeypointCount) {
            for (j in 0 until modelOutputChannels) {
                outputKeypoints[i][j] = outputBuffer.float // outputBuffer에서 float 값을 읽어와 할당
            }
        }

        return remapKeypoints(outputKeypoints)
    }

    private fun validateKeypoint(keypointsXyn: Array<FloatArray>, index: Int): Point {
        return try {
            // 인덱스가 유효한 범위 내에 있고, 해당 인덱스의 배열이 충분한 크기인지 확인
            if (index >= 0 && index < keypointsXyn.size && keypointsXyn[index].size >= 2) {
                // 파이썬의 .item()은 코틀린에서 직접 배열 접근으로 대체
                val x = keypointsXyn[index][0]
                val y = keypointsXyn[index][1]
                Point(x, y)
            } else {
                Log.w("TFLiteDogPoseDataSource", "Keypoint index $index out of bounds or insufficient data. Using default.")
                Point(0.5f, 0.5f) // 기본값 반환
            }
        } catch (e: Exception) {
            Log.e("TFLiteDogPoseDataSource", "Error validating keypoint at index $index: ${e.message}", e)
            Point(0.5f, 0.5f) // 예외 발생 시 기본값 반환
        }
    }

    private fun remapKeypoints(keypointsXyn: Array<FloatArray>): Keypoints {
        val nose = validateKeypoint(keypointsXyn, 16)
        val lowerLip = validateKeypoint(keypointsXyn, 17)
        val leftFrontShoulder = validateKeypoint(keypointsXyn, 2)
        val rightFrontShoulder = validateKeypoint(keypointsXyn, 8)
        val leftFrontAnkle = validateKeypoint(keypointsXyn, 0)
        val rightFrontAnkle = validateKeypoint(keypointsXyn, 6)
        val leftBackHip = validateKeypoint(keypointsXyn, 5)
        val rightBackHip = validateKeypoint(keypointsXyn, 11)
        val leftBackAnkle = validateKeypoint(keypointsXyn, 3)
        val rightBackAnkle = validateKeypoint(keypointsXyn, 9)
        val tailBase = validateKeypoint(keypointsXyn, 12)
        val tailTip = validateKeypoint(keypointsXyn, 13)

        return Keypoints(
            foreheadX = 0.5f, // 하드코딩
            foreheadY = 0.5f, // 하드코딩
            noseX = nose.x,
            noseY = nose.y,
            mouthCornersX = 0.5f, // 하드코딩
            mouthCornersY = 0.5f, // 하드코딩
            lowerLipX = lowerLip.x,
            lowerLipY = lowerLip.y,
            neckX = 0.5f, // 하드코딩
            neckY = 0.5f, // 하드코딩
            leftFrontShoulderX = leftFrontShoulder.x,
            leftFrontShoulderY = leftFrontShoulder.y,
            rightFrontShoulderX = rightFrontShoulder.x,
            rightFrontShoulderY = rightFrontShoulder.y,
            leftFrontAnkleX = leftFrontAnkle.x,
            leftFrontAnkleY = leftFrontAnkle.y,
            rightFrontAnkleX = rightFrontAnkle.x,
            rightFrontAnkleY = rightFrontAnkle.y,
            leftBackHipX = leftBackHip.x,
            leftBackHipY = leftBackHip.y,
            rightBackHipX = rightBackHip.x,
            rightBackHipY = rightBackHip.y,
            leftBackAnkleX = leftBackAnkle.x,
            leftBackAnkleY = leftBackAnkle.y,
            rightBackAnkleX = rightBackAnkle.x,
            rightBackAnkleY = rightBackAnkle.y,
            tailBaseX = tailBase.x,
            tailBaseY = tailBase.y,
            tailTipX = tailTip.x,
            tailTipY = tailTip.y
        )
    }

    fun close() {
        interpreter?.close()
        interpreter = null
        Log.d("TFLiteDogPoseDataSource", "TFLite interpreter closed.")
    }
}