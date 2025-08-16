package com.example.dogtranslator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.dogtranslator.ui.MungstagramScreen
import com.example.dogtranslator.ui.RealtimeFrameAnalysisScreen
import com.example.dogtranslator.ui.TranslatorScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyBottomNavBar()
        }
    }
}

@Preview(showBackground = true)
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
                0 -> PetCareTabScreen()
                1 -> MapTabScreen()
                2 -> MungstagramScreen()
                3 -> RealtimeFrameAnalysisScreen()
                4 -> MyPageTabScreen()
            }
        }
    }
}




@Composable
fun PetCareTabScreen() {
    Text("현재 선택된 탭: 펫케어")
}
@Composable
fun MapTabScreen() {
    Text("현재 선택된 탭: 지도")
}


@Composable
fun MyPageTabScreen() {
    Text("현재 선택된 탭: 마이페이지")
}