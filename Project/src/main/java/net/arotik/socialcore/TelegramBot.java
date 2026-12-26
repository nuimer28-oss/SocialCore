package net.arotik.socialcore.telegram.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.arotik.socialcore.SocialCoreConfig;
import net.arotik.socialcore.SocialcoreMod;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class TelegramBot {
    private final TelegramConfig config;
    private volatile boolean running = false;
    private Thread pollingThread = null;
    private HttpURLConnection activePollConn = null;
    private long lastUpdateId = 0;

    public TelegramBot(TelegramConfig config) {
        this.config = config;
        SocialcoreMod.registerBot(this);
    }

    public TelegramConfig getConfig() {
        return config;
    }

    public boolean hasValidToken() {
        String token = config.getBotToken();
        return token != null && !token.isEmpty() && !token.equals("YOUR_BOT_TOKEN_HERE");
    }

    public synchronized void start(MinecraftServer server) {
        stop();
        if (!hasValidToken() || !config.isAutoStartPolling()) {
            System.out.println("[SocialCore-TG] Старт отменён: невалидный токен или отключен polling.");
            return;
        }

        running = true;
        pollingThread = new Thread(() -> pollUpdates(server), "SocialCore-TG-" + Math.abs(config.getBotToken().hashCode()));
        pollingThread.setDaemon(true);
        pollingThread.start();
        System.out.println("[SocialCore-TG] Поток бота запущен. Прокси: " + getProxy());
    }

    public synchronized void stop() {
        running = false;
        if (activePollConn != null) {
            try { activePollConn.disconnect(); } catch (Exception ignored) {}
            activePollConn = null;
        }
        if (pollingThread != null) {
            pollingThread.interrupt();
            pollingThread = null;
        }
    }

    public void shutdown() {
        stop();
        SocialcoreMod.unregisterBot(this);
    }

    private String getApiUrl() {
        return "https://" + "api.telegram.org" + "/bot" + config.getBotToken();
    }

    private Proxy getProxy() {
        if (SocialCoreConfig.USE_PROXY.get()) {
            Proxy.Type type = "SOCKS".equalsIgnoreCase(SocialCoreConfig.PROXY_TYPE.get()) ? Proxy.Type.SOCKS : Proxy.Type.HTTP;
            return new Proxy(type, new InetSocketAddress(SocialCoreConfig.PROXY_HOST.get(), SocialCoreConfig.PROXY_PORT.get()));
        }
        return Proxy.NO_PROXY;
    }

    public void sendMessage(String text) {
        sendMessage(config.getDefaultChatId(), config.getDefaultTopicId(), text, null, null, null);
    }

    public void sendMessage(String chatId, int topicId, String text) {
        sendMessage(chatId, topicId, text, null, null, null);
    }

    public void sendMessage(String chatId, int topicId, String text, String parseMode, List<List<InlineButton>> buttons, Consumer<Integer> onMessageId) {
        if (!hasValidToken() || chatId == null || chatId.isEmpty()) return;

        CompletableFuture.runAsync(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("chat_id", chatId);
                if (topicId > 0) body.addProperty("message_thread_id", topicId);
                body.addProperty("text", text);
                if (parseMode != null && !parseMode.isEmpty()) body.addProperty("parse_mode", parseMode);

                if (buttons != null && !buttons.isEmpty()) {
                    JsonObject markup = new JsonObject();
                    JsonArray keyboard = new JsonArray();
                    for (List<InlineButton> row : buttons) {
                        JsonArray jsonRow = new JsonArray();
                        for (InlineButton btn : row) {
                            JsonObject jsonBtn = new JsonObject();
                            jsonBtn.addProperty("text", btn.text());
                            if (btn.callbackData() != null) jsonBtn.addProperty("callback_data", btn.callbackData());
                            if (btn.url() != null) jsonBtn.addProperty("url", btn.url());
                            jsonRow.add(jsonBtn);
                        }
                        keyboard.add(jsonRow);
                    }
                    markup.add("inline_keyboard", keyboard);
                    body.add("reply_markup", markup);
                }

                String response = executePostJson("sendMessage", body.toString());
                if (onMessageId != null) {
                    JsonObject root = JsonParser.parseString(response).getAsJsonObject();
                    if (root.get("ok").getAsBoolean()) {
                        onMessageId.accept(root.getAsJsonObject("result").get("message_id").getAsInt());
                    }
                }
            } catch (Exception e) {
                System.err.println("[SocialCore-TG] Ошибка sendMessage: " + e.getMessage());
                e.printStackTrace();
            }
        });
    }

    public void editMessageText(String chatId, int messageId, String newText, String parseMode) {
        if (!hasValidToken()) return;
        CompletableFuture.runAsync(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("chat_id", chatId);
                body.addProperty("message_id", messageId);
                body.addProperty("text", newText);
                if (parseMode != null) body.addProperty("parse_mode", parseMode);
                executePostJson("editMessageText", body.toString());
            } catch (Exception e) {
                System.err.println("[SocialCore-TG] Ошибка editMessageText: " + e.getMessage());
            }
        });
    }

    public void deleteMessage(String chatId, int messageId) {
        if (!hasValidToken()) return;
        CompletableFuture.runAsync(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("chat_id", chatId);
                body.addProperty("message_id", messageId);
                executePostJson("deleteMessage", body.toString());
            } catch (Exception e) {
                System.err.println("[SocialCore-TG] Ошибка deleteMessage: " + e.getMessage());
            }
        });
    }

    public void answerCallbackQuery(String callbackQueryId, String alertText, boolean showAlert) {
        if (!hasValidToken()) return;
        CompletableFuture.runAsync(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("callback_query_id", callbackQueryId);
                if (alertText != null) body.addProperty("text", alertText);
                body.addProperty("show_alert", showAlert);
                executePostJson("answerCallbackQuery", body.toString());
            } catch (Exception e) {
                System.err.println("[SocialCore-TG] Ошибка answerCallbackQuery: " + e.getMessage());
            }
        });
    }
    public void sendPhoto(byte[] imageBytes, String caption, Consumer<String> onUploadedFileId) {
        sendPhoto(config.getDefaultChatId(), config.getDefaultTopicId(), imageBytes, caption, onUploadedFileId);
    }

    public void sendPhoto(String chatId, int topicId, byte[] imageBytes, String caption, Consumer<String> onUploadedFileId) {
        sendMultipart("sendPhoto", "photo", "image.jpg", "image/jpeg", chatId, topicId, imageBytes, caption, res -> {
            if (onUploadedFileId != null) {
                JsonArray photos = res.getAsJsonArray("photo");
                onUploadedFileId.accept(photos.get(photos.size() - 1).getAsJsonObject().get("file_id").getAsString());
            }
        });
    }

    public void sendDocument(String chatId, int topicId, byte[] fileBytes, String fileName, String caption, Consumer<String> onUploadedFileId) {
        sendMultipart("sendDocument", "document", fileName, "application/octet-stream", chatId, topicId, fileBytes, caption, res -> {
            if (onUploadedFileId != null && res.has("document")) {
                onUploadedFileId.accept(res.getAsJsonObject("document").get("file_id").getAsString());
            }
        });
    }

    public byte[] downloadRawBytes(String fileId) {
        if (!hasValidToken() || fileId == null || fileId.isEmpty()) return new byte[0];
        try {
            String json = executeGet("getFile?file_id=" + fileId);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (!root.get("ok").getAsBoolean()) return new byte[0];

            String filePath = root.getAsJsonObject("result").get("file_path").getAsString();
            String downloadUrl = "https://" + "api.telegram.org" + "/file/bot" + config.getBotToken() + "/" + filePath;

            HttpURLConnection conn = (HttpURLConnection) URI.create(downloadUrl).toURL().openConnection(getProxy());
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            try (InputStream in = conn.getInputStream()) {
                return in.readAllBytes();
            }
        } catch (Exception e) {
            System.err.println("[SocialCore-TG] Ошибка downloadRawBytes: " + e.getMessage());
            return new byte[0];
        }
    }

    public byte[] downloadCompressedImage(String fileId, int maxDimension) {
        byte[] raw = downloadRawBytes(fileId);
        if (raw.length == 0) return raw;
        try (InputStream in = new ByteArrayInputStream(raw)) {
            BufferedImage original = ImageIO.read(in);
            if (original == null) return new byte[0];

            float scale = Math.min((float) maxDimension / original.getWidth(), (float) maxDimension / original.getHeight());
            if (scale > 1.0f) scale = 1.0f;

            int targetW = Math.max(16, (int) (original.getWidth() * scale));
            int targetH = Math.max(16, (int) (original.getHeight() * scale));

            BufferedImage resized = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2d = resized.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.drawImage(original, 0, 0, targetW, targetH, null);
            g2d.dispose();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(resized, "png", baos);
            return baos.toByteArray();
        } catch (Exception e) {
            return new byte[0];
        }
    }

    public String executeGet(String methodAndParams) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) URI.create(getApiUrl() + "/" + methodAndParams).toURL().openConnection(getProxy());
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(35000);
        return readResponse(conn);
    }

    public String executePostJson(String method, String jsonBody) throws Exception {
        System.out.println("[SocialCore-TG] POST -> " + method + " (Proxy: " + getProxy() + ")");
        HttpURLConnection conn = (HttpURLConnection) URI.create(getApiUrl() + "/" + method).toURL().openConnection(getProxy());
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

        try (var out = conn.getOutputStream()) {
            out.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }
        String response = readResponse(conn);
        System.out.println("[SocialCore-TG] Ответ <- " + response);
        return response;
    }

    private void sendMultipart(String method, String fieldName, String fileName, String mimeType,
                               String chatId, int topicId, byte[] bytes, String caption, Consumer<JsonObject> onResult) {
        if (!hasValidToken() || chatId == null || chatId.isEmpty() || bytes == null || bytes.length == 0) return;

        CompletableFuture.runAsync(() -> {
            try {
                String boundary = "---SocialCoreBoundary" + System.currentTimeMillis();
                String topicParam = (topicId > 0) ? "&message_thread_id=" + topicId : "";
                String capParam = (caption != null && !caption.isEmpty()) ? "&caption=" + URLEncoder.encode(caption, StandardCharsets.UTF_8) : "";

                HttpURLConnection conn = (HttpURLConnection) URI.create(getApiUrl() + "/" + method + "?chat_id=" + chatId + topicParam + capParam).toURL().openConnection(getProxy());
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(25000);
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

                try (var out = conn.getOutputStream()) {
                    String header = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + fieldName + "\"; filename=\"" + fileName + "\"\r\nContent-Type: " + mimeType + "\r\n\r\n";
                    out.write(header.getBytes(StandardCharsets.UTF_8));
                    out.write(bytes);
                    out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
                }

                String response = readResponse(conn);
                JsonObject root = JsonParser.parseString(response).getAsJsonObject();
                if (root.get("ok").getAsBoolean() && onResult != null) {
                    onResult.accept(root.getAsJsonObject("result"));
                }
            } catch (Exception e) {
                System.err.println("[SocialCore-TG] Ошибка " + method + ": " + e.getMessage());
            }
        });
    }

    private String readResponse(HttpURLConnection conn) throws Exception {
        int status = conn.getResponseCode();
        InputStream stream = (status >= 200 && status < 300) ? conn.getInputStream() : conn.getErrorStream();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            if (status != 200) throw new RuntimeException("HTTP " + status + ": " + sb);
            return sb.toString();
        }
    }

    private void pollUpdates(MinecraftServer server) {
        while (running) {
            try {
                HttpURLConnection conn = (HttpURLConnection) URI.create(getApiUrl() + "/getUpdates?offset=" + (lastUpdateId + 1) + "&timeout=30").toURL().openConnection(getProxy());
                activePollConn = conn;
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(35000);

                String body = readResponse(conn);
                if (!running) break;
                parseAndDispatch(body, server);
            } catch (Exception e) {
                if (!running) break;
                System.err.println("[SocialCore-TG] Ошибка polling: " + e.getMessage());
                try { Thread.sleep(5000); } catch (InterruptedException ignored) { break; }
            }
        }
    }

    private void parseAndDispatch(String jsonBody, MinecraftServer server) {
        JsonObject root = JsonParser.parseString(jsonBody).getAsJsonObject();
        if (!root.get("ok").getAsBoolean()) return;

        for (JsonElement element : root.getAsJsonArray("result")) {
            JsonObject update = element.getAsJsonObject();
            lastUpdateId = update.get("update_id").getAsLong();

            if (update.has("callback_query")) {
                JsonObject cb = update.getAsJsonObject("callback_query");
                JsonObject from = cb.getAsJsonObject("from");
                JsonObject msg = cb.getAsJsonObject("message");
                NeoForge.EVENT_BUS.post(new TelegramEvents.CallbackQueryReceived(
                        this, server,
                        cb.get("id").getAsString(),
                        cb.has("data") ? cb.get("data").getAsString() : "",
                        from.get("id").getAsString(),
                        from.get("first_name").getAsString(),
                        msg.getAsJsonObject("chat").get("id").getAsString(),
                        msg.get("message_id").getAsInt()
                ));
                continue;
            }

            if (!update.has("message")) continue;
            JsonObject msg = update.getAsJsonObject("message");

            int messageId = msg.get("message_id").getAsInt();
            String chatId = msg.getAsJsonObject("chat").get("id").getAsString();
            int topicId = msg.has("message_thread_id") ? msg.get("message_thread_id").getAsInt() : 0;

            JsonObject from = msg.getAsJsonObject("from");
 String senderId = from.get("id").getAsString();
            String senderName = from.get("first_name").getAsString();
            String senderUsername = from.has("username") ? from.get("username").getAsString() : "";

            String text = msg.has("text") ? msg.get("text").getAsString()
                    : (msg.has("caption") ? msg.get("caption").getAsString() : "");

            if (config.isBuiltInIdCommand() && (text.trim().equalsIgnoreCase("/id") || text.trim().toLowerCase().startsWith("/id@"))) {
                sendMessage(chatId, topicId, "📌 Chat ID: `" + chatId + "`\n📌 Topic ID: `" + topicId + "`", "Markdown", null, null);
                continue;
            }

            String photoFileId = null;
            if (msg.has("photo")) {
                JsonArray photos = msg.getAsJsonArray("photo");
                photoFileId = photos.get(photos.size() - 1).getAsJsonObject().get("file_id").getAsString();
            }

            String stickerFileId = null;
            if (msg.has("sticker")) {
                JsonObject sticker = msg.getAsJsonObject("sticker");
                stickerFileId = sticker.has("thumbnail")
                        ? sticker.getAsJsonObject("thumbnail").get("file_id").getAsString()
                        : sticker.get("file_id").getAsString();
            }

            String docFileId = msg.has("document") ? msg.getAsJsonObject("document").get("file_id").getAsString() : null;
            String voiceFileId = msg.has("voice") ? msg.getAsJsonObject("voice").get("file_id").getAsString() : null;

            String replyAuthor = null;
            String replyText = null;
            if (msg.has("reply_to_message")) {
                JsonObject reply = msg.getAsJsonObject("reply_to_message");
                if (!reply.has("forum_topic_created")) {
                    replyAuthor = reply.getAsJsonObject("from").get("first_name").getAsString();
                    replyText = reply.has("text") ? reply.get("text").getAsString() : "[Медиа]";
                    if (replyText.length() > 25) replyText = replyText.substring(0, 25) + "...";
                }
            }

            TelegramEvents.MessageReceived msgEvent = new TelegramEvents.MessageReceived(
                    this, server, messageId, chatId, topicId, senderId, senderName, senderUsername,
                    text, photoFileId, stickerFileId, docFileId, voiceFileId, replyAuthor, replyText, msg
            );
            NeoForge.EVENT_BUS.post(msgEvent);

            if (text.startsWith("/") && text.length() > 1) {
                String[] parts = text.substring(1).trim().split("\\s+");
                String cmdName = parts[0].toLowerCase();
                if (cmdName.contains("@")) cmdName = cmdName.substring(0, cmdName.indexOf('@'));
                String[] args = new String[parts.length - 1];
                System.arraycopy(parts, 1, args, 0, args.length);

                NeoForge.EVENT_BUS.post(new TelegramEvents.CommandReceived(this, server, msgEvent, cmdName, args));
            }
        }
    }
}