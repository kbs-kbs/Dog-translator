package com.example.dogtranslator.viewmodel

import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.dogtranslator.model.Keypoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.ArrayDeque
import kotlin.random.Random

class TranslatorViewModel : ViewModel() {
    private val _results = MutableStateFlow<List<Keypoints>>(emptyList())
    val results: StateFlow<List<Keypoints>> get() = _results

    private val _emotion = MutableStateFlow<Int?>(null)
    val emotion: StateFlow<Int?> get() = _emotion

    private val resultQueue = ArrayDeque<Keypoints>()

    private var lastAnalysisTime: Long = 0
    private val ANALYSIS_INTERVAL_MS = 200L

    // 프레임 들어올 때 분석 (ImageAnalysis의 setAnalyzer에서 호출됨)
    fun sendFrame(imageProxy: ImageProxy) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (now - lastAnalysisTime >= ANALYSIS_INTERVAL_MS) {
                lastAnalysisTime = now

                // 이미지 분석 → 키포인트 추출
                val keypoints = runKeypointsModel(imageProxy) // 직접 구현 필요
                addResult(keypoints)

                // imageProxy 사용 완료! 꼭 해주세요
                imageProxy.close()
            } else {
                imageProxy.close()
            }
        }
    }

    private fun addResult(result: Keypoints) {
        if (resultQueue.size >= 10) resultQueue.removeFirst()
        resultQueue.addLast(result)
        _results.value = resultQueue.toList()
    }

    // 2초마다 감정분석 코루틴(별도 론칭)
    init {
        viewModelScope.launch {
            while (true) {
                if (resultQueue.size == 10) {
                    val emotionResult = runEmotionModel(resultQueue.toList()) // 직접 구현 필요
                    _emotion.value = emotionResult
                }
                delay(2000)
            }
        }
    }

    // 이미지에서 Keypoints 임의생성 (dummy)
    suspend fun runKeypointsModel(imageProxy: ImageProxy): Keypoints {
        fun rand() = Random.nextFloat() * 1000f // 0~1000 사이 랜덤값
        return Keypoints(
            foreheadX = rand(), foreheadY = rand(),
            noseX = rand(), noseY = rand(),
            mouthCornersX = rand(), mouthCornersY = rand(),
            lowerLipX = rand(), lowerLipY = rand(),
            neckX = rand(), neckY = rand(),
            leftFrontShoulderX = rand(), leftFrontShoulderY = rand(),
            rightFrontShoulderX = rand(), rightFrontShoulderY = rand(),
            leftFrontAnkleX = rand(), leftFrontAnkleY = rand(),
            rightFrontAnkleX = rand(), rightFrontAnkleY = rand(),
            leftBackHipX = rand(), leftBackHipY = rand(),
            rightBackHipX = rand(), rightBackHipY = rand(),
            leftBackAnkleX = rand(), leftBackAnkleY = rand(),
            rightBackAnkleX = rand(), rightBackAnkleY = rand(),
            tailBaseX = rand(), tailBaseY = rand(),
            tailTipX = rand(), tailTipY = rand()
        )
    }

    // Keypoints 시퀀스에서 감정 임의생성 (0~5)
    suspend fun runEmotionModel(sequence: List<Keypoints>): Int {
        return Random.nextInt(0, 6) // 0~5 중 하나 반환
    }
}
