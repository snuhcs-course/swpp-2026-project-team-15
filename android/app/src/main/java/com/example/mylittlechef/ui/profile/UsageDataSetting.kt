// AI-generated with Claude Code (Opus 5.5), 2026-11-20; reviewed by Jaehyuk Choi.
package com.example.mylittlechef.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mylittlechef.viewmodel.UsageDataViewModel

/** One wording for what is and is not sent, shared by the notice, the switch and the ⓘ dialog. */
internal object UsageDataCopy {
    const val TITLE = "사용 기록 보내기"
    const val WHAT = "베타 기간에는 방문한 화면, 사용 시간, 오류 정보를 익명으로 모아 앱을 개선하는 데 써요."
    const val NOT = "재료 이름, 사진, 별명은 수집하지 않아요. 이 설정은 내 정보에서 언제든 바꿀 수 있어요."
    const val SETTING_SUMMARY = "화면 사용과 오류 정보만 익명으로 보내요. 재료·사진·별명은 포함하지 않으며, 언제든 끌 수 있어요."
}

/** Shown once, before anything is sent. */
@Composable
fun UsageDataNotice(usage: UsageDataViewModel) {
    if (!usage.showNotice) return
    AlertDialog(
        onDismissRequest = {},
        title = { Text("사용 기록 수집 안내") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(UsageDataCopy.WHAT)
                Text(UsageDataCopy.NOT)
            }
        },
        confirmButton = {
            TextButton(onClick = { usage.answerNotice(true) }, modifier = Modifier.testTag("usage-accept")) { Text("보내기") }
        },
        dismissButton = {
            TextButton(onClick = { usage.answerNotice(false) }, modifier = Modifier.testTag("usage-decline")) { Text("보내지 않기") }
        }
    )
}

@Composable
fun UsageDataSwitch(usage: UsageDataViewModel) {
    val state = usage.state ?: return
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                UsageDataCopy.TITLE,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                UsageDataCopy.SETTING_SUMMARY,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = state.enabled,
            onCheckedChange = usage::setEnabled,
            modifier = Modifier.testTag("usage-switch")
        )
    }
}
