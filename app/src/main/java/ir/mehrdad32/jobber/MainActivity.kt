package ir.mehrdad32.jobber

import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.mehrdad32.jobber.ui.JobberApp

class MainActivity : ComponentActivity() {
    private var incoming by mutableStateOf<String?>(null)
    private var reminderIncoming by mutableStateOf<String?>(null)
    override fun onResume() {
        super.onResume()
        ir.mehrdad32.jobber.data.ReminderStore.get(this).deliverDue("foreground")
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        accept(intent)
        setContent {
            val vm: JobberViewModel = viewModel()
            val context = LocalContext.current
            JobberApp(vm, incoming, { incoming = null },
                reminderIncoming = reminderIncoming, consumeReminder = { reminderIncoming = null },
                open = { url ->
                    if (Uri.parse(url).scheme in listOf("http", "https")) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }
                },
                share = { text ->
                    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(intent, "معرفی فرصت شغلی"))
                }, askChatGPT = { text -> openChatGPT(context, text) })
        }
    }
    private fun openChatGPT(context: Context, text: String) {
        val pkg = "com.openai.chatgpt"
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Jobber · تحلیل آگهی", text))
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .setPackage(pkg).putExtra(Intent.EXTRA_TEXT, text)
        if (runCatching { context.startActivity(send) }.isSuccess) {
            Toast.makeText(context, "متن آگهی کپی شد؛ در صورت نیاز آن را در چت جدید جای‌گذاری کن.", Toast.LENGTH_LONG).show()
            return
        }
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null && runCatching { context.startActivity(launch) }.isSuccess) {
            Toast.makeText(context, "متن کپی شد؛ در چت جدید جای‌گذاری کن.", Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(context, "متن کپی شد؛ در ChatGPT جای‌گذاری کن.", Toast.LENGTH_LONG).show()
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/"))) }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        accept(intent)
    }
    private fun accept(intent: Intent?) {
        if (intent?.action == ir.mehrdad32.jobber.data.ReminderStore.ACTION_OPEN) {
            reminderIncoming = intent.data?.lastPathSegment
        }
        if (intent?.action == Intent.ACTION_SEND) {
            incoming = Regex("https?://[^\\s]+").find(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())?.value
        }
    }
}
