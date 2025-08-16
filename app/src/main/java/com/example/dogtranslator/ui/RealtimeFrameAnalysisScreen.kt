package com.example.dogtranslator.ui

import android.Manifest
import android.util.Log
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dogtranslator.viewmodel.TranslatorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.Executors // 백그라운드 스레드용 ExecutorService

// Accompanist Permissions 관련 import (권한 요청 사용 시)
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.shouldShowRationale


@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun RealtimeFrameAnalysisScreen(
    viewModel: TranslatorViewModel = viewModel() // ViewModel 주입 (Hilt 또는 Factory 사용)
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope() // Coroutine Scope
    val results by viewModel.results.collectAsState() // ViewModel의 번역 결과 수집

    // 카메라 권한 요청
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)

    LaunchedEffect(cameraPermissionState.status) {
        if (!cameraPermissionState.status.isGranted && !cameraPermissionState.status.shouldShowRationale) {
            cameraPermissionState.launchPermissionRequest()
        }
    }

    // 이미지 분석에 사용할 백그라운드 Executor 생성 (UI 스레드 블로킹 방지)
    val imageAnalysisExecutor = remember { Executors.newSingleThreadExecutor() }

    // Composable이 화면에서 사라질 때 Executor를 종료하도록 처리 (메모리 누수 방지)
    DisposableEffect(Unit) {
        onDispose {
            imageAnalysisExecutor.shutdown() // Executor 종료
        }
    }

    if (!cameraPermissionState.status.isGranted) {
        // 권한이 없을 경우 메시지 표시
        Column(modifier = Modifier.fillMaxSize()) {
            Text("카메라 권한이 필요합니다.", modifier = Modifier.fillMaxWidth())
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.weight(1f), // 카메라 미리보기 영역
                factory = { ctx ->
                    val previewView = PreviewView(ctx) // CameraX 프리뷰를 위한 View
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()

                        // 1. Preview Use Case: 카메라 영상을 화면에 표시
                        val previewUseCase = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                        // 2. ImageAnalysis Use Case: 실시간 프레임 분석
                        val imageAnalysisUseCase = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build().apply {
                                setAnalyzer(imageAnalysisExecutor) { imageProxy ->
                                    viewModel.sendFrame(imageProxy)
                                }
                            }

                        try {
                            // 기존 Use Case 바인딩 해제 후 재바인딩 (생명주기에 따라 자동으로 처리)
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner, // Composable의 라이프사이클에 연결
                                CameraSelector.DEFAULT_BACK_CAMERA, // 기본 후면 카메라
                                previewUseCase, // 프리뷰 Use Case
                                imageAnalysisUseCase // 이미지 분석 Use Case
                            )
                        } catch (e: Exception) {
                            Log.e("CameraX", "카메라 바인딩 실패: ${e.message}", e)
                            Toast.makeText(ctx, "카메라 실행 오류: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    }, ContextCompat.getMainExecutor(ctx)) // CameraProviderFuture의 콜백은 메인 스레드에서 처리

                    previewView // AndroidView가 생성할 View를 반환
                }
            )

            // 키포인트 10개 + 감정 결과 표시 영역
            Column(modifier = Modifier.weight(1f).padding(16.dp)) {
                Text(
                    text = "최근 10개 키포인트 시퀀스:"
                )

                // Keypoints 리스트 (예시로 간결하게 각 keypoint id, 좌표 등 출력)
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(results) { keypoint ->
                        Text(text = keypoint.toString())
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "감정 분류 결과:",
                )
                // 감정값이 있으면 표시, 아니면 대기 메시지
                val emotion = viewModel.emotion.collectAsState().value
                Text(
                    text = emotion?.let { "감정: $it (0~5)" } ?: "분류 대기중..."
                )
            }
        }
    }
}