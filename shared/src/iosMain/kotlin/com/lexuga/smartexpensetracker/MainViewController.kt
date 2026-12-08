package com.lexuga.smartexpensetracker

import androidx.compose.ui.window.ComposeUIViewController
import com.lexuga.smartexpensetracker.di.initKoin
import com.lexuga.smartexpensetracker.ui.ExpenseApp
import platform.UIKit.UIViewController

fun MainViewController() = ComposeUIViewController(
    configure = {
        initKoin()
    }
) {
    ExpenseApp()
}