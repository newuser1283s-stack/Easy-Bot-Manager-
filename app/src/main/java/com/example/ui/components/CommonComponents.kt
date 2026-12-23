package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.ui.theme.CodeComment
import com.example.ui.theme.CodeFunction
import com.example.ui.theme.CodeKeyword
import com.example.ui.theme.CodeNumber
import com.example.ui.theme.CodeString
import com.example.ui.theme.CodeTag
import com.example.ui.theme.CodeVariable
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBgDark
import com.example.ui.theme.StatusErrorBgLight
import com.example.ui.theme.StatusRunning
import com.example.ui.theme.StatusRunningBgDark
import com.example.ui.theme.StatusRunningBgLight
import com.example.ui.theme.StatusStopped
import com.example.ui.theme.StatusStoppedBgDark
import com.example.ui.theme.StatusStoppedBgLight
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

fun formatTimestamp(ts: Timestamp?): String {
  val date = ts?.toDate() ?: return "Just now"
  return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(date)
}

fun formatShortDate(ts: Timestamp?): String {
  val date = ts?.toDate() ?: return "Today"
  return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
}

@Composable
fun BotStatusChip(status: String, modifier: Modifier = Modifier) {
  val strings = LocalAppStrings.current
  val isDark = MaterialTheme.colorScheme.background.red < 0.3f
  val (dotColor, bgColor, label) = when (status.lowercase()) {
    "running" -> Triple(
      StatusRunning,
      if (isDark) StatusRunningBgDark else StatusRunningBgLight,
      strings.running,
    )
    "error" -> Triple(
      StatusError,
      if (isDark) StatusErrorBgDark else StatusErrorBgLight,
      strings.error,
    )
    else -> Triple(
      StatusStopped,
      if (isDark) StatusStoppedBgDark else StatusStoppedBgLight,
      strings.stopped,
    )
  }

  val pulse = if (status.equals("running", ignoreCase = true)) {
    val inf = rememberInfiniteTransition(label = "pulse")
    val a by inf.animateFloat(
      initialValue = 0.45f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
      label = "alpha",
    )
    a
  } else 1f

  Surface(
    modifier = modifier,
    shape = CircleShape,
    color = bgColor,
    border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .alpha(pulse)
          .clip(CircleShape)
          .background(dotColor),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = dotColor,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun MetricCard(
  title: String,
  value: String,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = accentColor.copy(alpha = 0.14f),
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
          }
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
fun SectionHeader(
  title: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
    )
    if (actionLabel != null && onAction != null) {
      TextButton(onClick = onAction) {
        Text(actionLabel, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
fun EmptyStateView(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(60.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        }
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (actionLabel != null && onAction != null) {
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
          Text(actionLabel)
        }
      }
    }
  }
}

@Composable
fun ConfirmDialog(
  title: String,
  message: String,
  confirmLabel: String,
  isDestructive: Boolean = false,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(message) },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors = if (isDestructive) {
          ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        } else ButtonDefaults.buttonColors(),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(LocalAppStrings.current.cancel)
      }
    },
  )
}

/**
 * Lightweight PHP Syntax Highlighting VisualTransformation for the Compose PHP Code Editor.
 */
class PhpSyntaxTransformation : VisualTransformation {
  private val keywordRegex = Regex("\\b(if|elseif|else|function|return|true|false|null|foreach|as|while|for|echo|array|switch|case|break|default)\\b")
  private val variableRegex = Regex("\\$[a-zA-Z_][a-zA-Z0-9_]*")
  private val functionRegex = Regex("\\b(sendMessage|sendPhoto|sendDocument|editMessageText|answerCallbackQuery|deleteMessage|str_contains|strtolower|strtoupper|trim|strlen|strpos|json_encode|json_decode)\\b")
  private val tagRegex = Regex("(<\\?php|\\?>)")
  private val stringRegex = Regex("(\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*')")
  private val commentRegex = Regex("(//[^\\n]*|#[^\\n]*|/\\*[\\s\\S]*?\\*/)")
  private val numberRegex = Regex("\\b\\d+(\\.\\d+)?\\b")

  override fun filter(text: AnnotatedString): TransformedText {
    val raw = text.text
    val highlighted = buildAnnotatedString {
      append(raw)
      numberRegex.findAll(raw).forEach { addStyle(SpanStyle(color = CodeNumber), it.range.first, it.range.last + 1) }
      keywordRegex.findAll(raw).forEach { addStyle(SpanStyle(color = CodeKeyword, fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1) }
      functionRegex.findAll(raw).forEach { addStyle(SpanStyle(color = CodeFunction, fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1) }
      variableRegex.findAll(raw).forEach { addStyle(SpanStyle(color = CodeVariable), it.range.first, it.range.last + 1) }
      stringRegex.findAll(raw).forEach { addStyle(SpanStyle(color = CodeString), it.range.first, it.range.last + 1) }
      tagRegex.findAll(raw).forEach { addStyle(SpanStyle(color = CodeTag, fontWeight = FontWeight.Bold), it.range.first, it.range.last + 1) }
      commentRegex.findAll(raw).forEach { addStyle(SpanStyle(color = CodeComment), it.range.first, it.range.last + 1) }
    }
    return TransformedText(highlighted, OffsetMapping.Identity)
  }
}
