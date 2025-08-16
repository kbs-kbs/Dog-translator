// ImageExtensions.kt 파일
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import android.graphics.BitmapFactory
import android.graphics.Color
import org.tensorflow.lite.DataType
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer

// ImageProxy를 Bitmap으로 변환하는 함수
fun ImageProxy.toBitmap(): Bitmap {
    val yBuffer = planes[0].buffer
    val uBuffer = planes[1].buffer
    val vBuffer = planes[2].buffer

    val ySize = yBuffer.remaining()
    val uSize = uBuffer.remaining()
    val vSize = vBuffer.remaining()

    val nv21 = ByteArray(ySize + uSize + vSize)
    yBuffer.get(nv21, 0, ySize)
    vBuffer.get(nv21, ySize, vSize)
    uBuffer.get(nv21, ySize + vSize, uSize)

    val yuvImage = YuvImage(nv21, ImageFormat.NV21, width, height, null)
    val out = ByteArrayOutputStream()
    yuvImage.compressToJpeg(Rect(0, 0, width, height), 80, out)
    val imageBytes = out.toByteArray()
    return BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
}

// ImageProxy를 TFLite 입력용 TensorBuffer로 변환하는 함수 ⭐
fun ImageProxy.toTensorBuffer(targetSize: Int, dataType: DataType): TensorBuffer? {
    val bitmap = toBitmap() ?: return null // 먼저 Bitmap으로 변환
    val scaledBitmap = scaleBitmapAndPad(bitmap, targetSize, Color.BLACK.toInt()) ?: return null

    val imageProcessor = ImageProcessor.Builder()
        .build()

    val tensorImage = TensorImage(dataType).apply { load(scaledBitmap) }
    val processedImage = imageProcessor.process(tensorImage)

    return TensorBuffer.createFixedSize(
        intArrayOf(1, targetSize, targetSize, 3),
        dataType
    ).apply { loadBuffer(processedImage.buffer) }
}

fun scaleBitmapAndPad(originalBitmap: Bitmap, targetSize: Int, padColor: Int): Bitmap? {
    if (originalBitmap.width == 0 || originalBitmap.height == 0) {
        return null // 유효하지 않은 비트맵
    }

    val aspectRatio = originalBitmap.width.toFloat() / originalBitmap.height.toFloat()
    val targetAspectRatio = targetSize.toFloat() / targetSize.toFloat() // 정사각형은 항상 1.0

    val scaledWidth: Int
    val scaledHeight: Int

    if (aspectRatio > targetAspectRatio) { // 원본이 가로로 더 김 (타겟보다)
        scaledWidth = targetSize
        scaledHeight = (targetSize / aspectRatio).toInt()
    } else { // 원본이 세로로 더 길거나 정사각형
        scaledHeight = targetSize
        scaledWidth = (targetSize * aspectRatio).toInt()
    }

    val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, scaledWidth, scaledHeight, true)

    // 패딩할 새로운 비트맵 생성 (targetSize x targetSize 크기)
    val paddedBitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(paddedBitmap)
    canvas.drawColor(padColor) // 패딩 색상으로 배경 채우기

    // 스케일링된 비트맵을 중앙에 그리기
    val left = (targetSize - scaledWidth) / 2f
    val top = (targetSize - scaledHeight) / 2f
    canvas.drawBitmap(scaledBitmap, left, top, null)

    scaledBitmap.recycle() // 중간에 생성된 스케일링 비트맵 재활용 (메모리 관리)

    return paddedBitmap
}