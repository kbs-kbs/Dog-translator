package com.example.dogtranslator.ui

import android.util.Log
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dogtranslator.viewmodel.TranslatorViewModel
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@Composable
fun TranslatorScreen(vm: TranslatorViewModel = viewModel()) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val results by vm.results.collectAsState() // 호출시 by 뒤의 위임자의 값을 가져옴.
    // val 이니까 대입은 불가능. var이면 위임자의 세터로 값이 들어감 따라서 사실상 위임자의 값이 변함
    // collectAsState()는 StateFlow<List<String>>를 State<List<String>>로 바꿈
    Column {
        AndroidView( // ... 카메라 프리뷰 (위쪽)
            modifier = Modifier.weight(1f), // 형제 컴포저블과의 비율 1
            factory = { ctx ->
                val previewView = PreviewView(ctx)

                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()

                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val analyzer = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    var lastTime = 0L
                    // 🚨 Executor를 백그라운드 스레드로 변경 (예: CameraX의 기본 이미지 분석 Executor)
                    // ContextCompat.getMainExecutor(ctx) 대신 Executors.newSingleThreadExecutor() 등을 사용
                    val imageAnalysisExecutor = Executors.newSingleThreadExecutor() // <-- 이걸 추가
                    analyzer.setAnalyzer(imageAnalysisExecutor) { imageProxy -> // <-- 여기에 이 Executor를 사용
                        val now = System.currentTimeMillis()
                        if (now - lastTime >= 200) {
                            lastTime = now
                            coroutineScope.launch(Dispatchers.IO) { // <-- 이미지 처리를 IO 스레드로
                                try {
                                    val bitmap = imageProxy.toBitmap()
                                    // val jpeg = bitmap.toJpegByteArray()
                                    // vm.sendFrame(jpeg)
                                } catch (e: Exception) {
                                    Log.e("ImageAnalysis", "Image processing error", e)
                                } finally {
                                    imageProxy.close() // 처리 완료 후 또는 오류 발생 시에도 닫아야 함
                                }
                            }
                        } else {
                            imageProxy.close() // 200ms 조건에 맞지 않으면 즉시 닫기
                        }
                    }

                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analyzer
                        )
                    } catch (e: Exception) {
                        Toast.makeText(ctx, "카메라 실행 실패: ${e.message}", Toast.LENGTH_SHORT).show()
                        Log.e("CameraX", "Error: ", e)
                    }
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            }
        )

        LazyColumn(modifier = Modifier.weight(1f)) { // 키포인트 결과 목록 (아래쪽) 형제 컴포저블과의 비율 1
            items(results) { res ->
                // Text(text = res)
            }
        } // 리사이클러뷰 비슷한 것, items는 LazyColumn의 메서드
    }
}