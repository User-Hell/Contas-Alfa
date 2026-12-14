package br.com.contasalfa

import android.content.Context
import android.os.Bundle
import android.os.Process
import androidx.activity.OnBackPressedCallback

class DemoActivity : MainActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(DemoEnvironment.storageContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        check(DemoEnvironment.active)
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishDemo()
        })
    }
}

internal fun MainActivity.finishDemo() {
    check(DemoEnvironment.active)
    finishAndRemoveTask()
    Process.killProcess(Process.myPid())
}
