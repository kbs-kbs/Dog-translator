package com.example.myapplication

import android.Manifest
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyBottomNavBar()
        }
    }
}

@Composable
fun MyBottomNavBar() {
    var selectedItem by remember { mutableIntStateOf(0) }
    val items = listOf("펫케어", "지도", "멍스타그램", "번역기", "마이페이지")
    val icons = listOf(
        Icons.Outlined.FavoriteBorder,        // 펫케어
        Icons.Outlined.Map,         // 지도
        Icons.Outlined.Pets,      // 멍스타그램
        Icons.Outlined.Language,   // 번역기
        Icons.Outlined.AccountCircle       // 마이페이지
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                items.forEachIndexed { index, item ->
                    NavigationBarItem(
                        icon = { Icon(icons[index], contentDescription = null) }, // 아이콘 (예시)
                        label = { Text(item) }, // 텍스트 라벨
                        selected = selectedItem == index, // 현재 선택된 탭인지
                        onClick = { selectedItem = index } // 클릭하면 선택된 탭 변경
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            when (selectedItem) {
                0 -> PetCareScreen()
                1 -> MapScreen()
                2 -> MungstagramScreen()
                3 -> TranslatorScreen()
                4 -> MyPageScreen()
            }
        }
    }
}

@Composable
fun PetCareScreen() {
    Text("현재 선택된 탭: 펫케어")
}
@Composable
fun MapScreen() {
    Text("현재 선택된 탭: 지도")
}
@Composable
fun MungstagramScreen() {
    Text("현재 선택된 탭: 멍스타그램")
}
@Composable
fun TranslatorScreen() {
    CameraPreviewScreen()
}
@Composable
fun MyPageScreen() {
    Text("현재 선택된 탭: 마이페이지")
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraPreviewScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // 카메라 권한 요청
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)

    LaunchedEffect(cameraPermissionState.status) {
        if (!cameraPermissionState.status.isGranted && !cameraPermissionState.status.shouldShowRationale) {
            cameraPermissionState.launchPermissionRequest()
        }
    }

    if (!cameraPermissionState.status.isGranted) {
        // 권한이 없을 경우 메시지 표시
        Column(modifier = Modifier.fillMaxSize()) {
            Text("카메라 권한이 필요합니다.", modifier = Modifier.fillMaxWidth())
        }
    } else {
        // 카메라 미리보기 View 생성
        AndroidView(
            factory = { ctx ->
                // PreviewView 생성 및 반환
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = CameraPreview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    // 기본 후면 카메라 선택 (원하는 카메라로 변경 가능)
                    val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                    try {
                        // 기존 바인딩 해제
                        cameraProvider.unbindAll()
                        // 카메라를 라이프사이클에 바인딩
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview
                        )
                    } catch (exc: Exception) {
                        // 에러 처리
                        Log.e("CameraPreview", "카메라 바인딩 실패", exc)
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize() // 화면 전체 채우기
        )
    }
}
