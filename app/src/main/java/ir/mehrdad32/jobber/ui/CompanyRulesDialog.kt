package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.mehrdad32.jobber.domain.*

@Composable
internal fun CompanyRuleButton(rule: CompanyRule, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val color = when (rule) {
        CompanyRule.WHITE -> c.primary
        CompanyRule.BLACK -> c.error
        CompanyRule.NEUTRAL -> c.onSurfaceVariant
    }
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(when (rule) {
            CompanyRule.WHITE -> Icons.Default.Star
            CompanyRule.BLACK -> Icons.Default.Close
            CompanyRule.NEUTRAL -> Icons.AutoMirrored.Filled.List
        }, contentDescription = "وضعیت شرکت: ${rule.fa}، تغییر وضعیت", tint = color)
    }
}

@Composable
internal fun CompanyRulesDialog(rules: CompanyRules, close: () -> Unit, setWhiteOnly: (Boolean) -> Unit, edit: (String) -> Unit) {
    val entries = rules.entries()
    AlertDialog(
        onDismissRequest = close,
        title = { JobText("لیست سفید و سیاه شرکت‌ها") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                JobText("شرکت‌های سیاه فقط از رادار پنهان می‌شوند؛ سوابق، درخواست‌ها و ذخیره‌ها باقی می‌مانند.", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = rules.whiteOnly, onCheckedChange = setWhiteOnly)
                    JobText("فقط شرکت‌های لیست سفید در رادار", Modifier.weight(1f))
                }
                JobText("سفید: ${rules.white.size} · سیاه: ${rules.black.size}", style = MaterialTheme.typography.labelMedium)
                OutlinedButton(onClick = { edit("") }, modifier = Modifier.fillMaxWidth()) { JobText("افزودن نام شرکت") }
                if (entries.isEmpty()) JobText("هنوز شرکتی در این فهرست‌ها نیست.", style = MaterialTheme.typography.bodySmall)
                else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 230.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(entries, key = { companyRuleKey(it.first) }) { (name, rule) ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                JobText(name, style = MaterialTheme.typography.bodyMedium)
                                JobText(rule.fa, style = MaterialTheme.typography.labelSmall,
                                    color = if (rule == CompanyRule.BLACK) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            }
                            CompanyRuleButton(rule) { edit(name) }
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { JobText("بستن") } }
    )
}

@Composable
internal fun CompanyRuleEditor(initialName: String, rules: CompanyRules, close: () -> Unit, save: (String, CompanyRule) -> Unit) {
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    var selected by rememberSaveable(initialName) { mutableStateOf(rules.rule(initialName).name) }
    val rule = CompanyRule.entries.first { it.name == selected }
    val valid = companyRuleKey(name).isNotBlank() && name.trim().length <= 160
    AlertDialog(
        onDismissRequest = close,
        title = { JobText("وضعیت شرکت") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(name, { name = it }, singleLine = true, readOnly = initialName.isNotBlank(),
                    label = { JobText("نام شرکت") }, modifier = Modifier.fillMaxWidth())
                CompanyRule.entries.forEach { option ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = rule == option, onClick = { selected = option.name })
                        JobText(option.fa)
                    }
                }
                JobText("نام با نرمال‌سازی فاصله و حروف فارسی تطبیق داده می‌شود. نام‌های متفاوت را جداگانه اضافه کنید.",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { save(name.trim(), rule) }) { JobText("ذخیره") } },
        dismissButton = { TextButton(onClick = close) { JobText("انصراف") } }
    )
}
