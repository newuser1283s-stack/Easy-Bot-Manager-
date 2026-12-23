package com.example.data.php

/**
 * Documented SDK reference and external PHP 8.2+ Webhook Runtime blueprint
 * for users connecting a dedicated 24/7 HTTPS PHP server.
 */
object PhpRuntimeDocs {
  val sdkReference = """
    Available Update Variables
    • ${'$'}text — Incoming message text
    • ${'$'}chat_id — Telegram chat ID
    • ${'$'}user_id — Sender Telegram user ID
    • ${'$'}first_name — Sender first name
    • ${'$'}username — Sender @username
    • ${'$'}message_id — Message ID
    • ${'$'}callback_data — Inline button callback payload
    • ${'$'}callback_query_id — Callback query ID

    Telegram Bot SDK Functions
    • sendMessage(${'$'}chat_id, ${'$'}text, ${'$'}replyMarkupJson?)
    • sendPhoto(${'$'}chat_id, ${'$'}photoUrl, ${'$'}caption?)
    • sendDocument(${'$'}chat_id, ${'$'}docUrl, ${'$'}caption?)
    • editMessageText(${'$'}chat_id, ${'$'}message_id, ${'$'}newText)
    • answerCallbackQuery(${'$'}callback_query_id, ${'$'}alertText)

    Direct Polling vs External PHP 8.2+ Webhook
    • Direct Polling mode executes safe PHP if/elseif/else scripts directly on this device while the app is open, calling the official api.telegram.org endpoints.
    • For full unrestricted PHP 8.2+ execution, MySQL, background queues, and 24/7 uptime, deploy the isolated webhook worker below on HTTPS and set its URL in Bot Settings → Webhook URL.
  """.trimIndent()

  val externalPhpBackendGuide = """
    // webhook_worker.php — Minimal Isolated PHP 8.2+ Entrypoint
    <?php
    declare(strict_types=1);
    header('Content-Type: application/json');

    ${'$'}botToken = getenv('TELEGRAM_BOT_TOKEN');
    if (!${'$'}botToken) { http_response_code(500); exit('Missing token'); }

    ${'$'}update = json_decode(file_get_contents('php://input'), true) ?: [];
    ${'$'}msg = ${'$'}update['message'] ?? [];
    ${'$'}cb  = ${'$'}update['callback_query'] ?? [];

    ${'$'}chat_id = ${'$'}msg['chat']['id'] ?? (${'$'}cb['message']['chat']['id'] ?? 0);
    ${'$'}text    = ${'$'}msg['text'] ?? '';
    ${'$'}first_name = ${'$'}msg['from']['first_name'] ?? '';
    ${'$'}callback_data = ${'$'}cb['data'] ?? '';
    ${'$'}callback_query_id = ${'$'}cb['id'] ?? '';

    function sendMessage(${'$'}chatId, string ${'$'}text): void {
        global ${'$'}botToken;
        ${'$'}url = "https://api.telegram.org/bot{${'$'}botToken}/sendMessage";
        ${'$'}ctx = stream_context_create([
            'http' => [
                'method' => 'POST',
                'header' => "Content-Type: application/json\r\n",
                'content' => json_encode(['chat_id' => ${'$'}chatId, 'text' => ${'$'}text])
            ]
        ]);
        @file_get_contents(${'$'}url, false, ${'$'}ctx);
    }

    // Run isolated per-bot file inside restricted container/chroot with disable_functions
    // Recommended php.ini: disable_functions=exec,shell_exec,system,passthru,popen,proc_open
    echo json_encode(['ok' => true]);
    ?>
  """.trimIndent()
}
