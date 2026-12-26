package net.arotik.socialcore.telegram.api;

import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

public class TelegramEvents {

    public static class MessageReceived extends Event {
        public final TelegramBot bot;
        public final MinecraftServer server;
        public final int messageId;
        public final String chatId;
        public final int topicId;
        public final String senderId;
        public final String senderName;
        public final String senderUsername;
        public final String text;
        public final String photoFileId;
        public final String stickerFileId;
        public final String documentFileId;
        public final String voiceFileId;
        public final String replyAuthor;
        public final String replyText;
        public final JsonObject rawMessage;

        public MessageReceived(TelegramBot bot, MinecraftServer server, int messageId, String chatId, int topicId,
                               String senderId, String senderName, String senderUsername,
                               String text, String photoFileId, String stickerFileId,
                               String documentFileId, String voiceFileId,
                               String replyAuthor, String replyText, JsonObject rawMessage) {
            this.bot = bot;
            this.server = server;
            this.messageId = messageId;
            this.chatId = chatId;
            this.topicId = topicId;
            this.senderId = senderId;
            this.senderName = senderName;
            this.senderUsername = senderUsername;
            this.text = text;
            this.photoFileId = photoFileId;
            this.stickerFileId = stickerFileId;
            this.documentFileId = documentFileId;
            this.voiceFileId = voiceFileId;
            this.replyAuthor = replyAuthor;
            this.replyText = replyText;
            this.rawMessage = rawMessage;
        }

        public boolean isDefaultChat() {
            String defChat = bot.getConfig().getDefaultChatId();
            if (defChat.isEmpty() || !this.chatId.equals(defChat)) return false;
            int defTopic = bot.getConfig().getDefaultTopicId();
            return defTopic == 0 || this.topicId == defTopic;
        }
    }

    public static class CommandReceived extends Event {
        public final TelegramBot bot;
        public final MinecraftServer server;
        public final MessageReceived sourceMessage;
        public final String command;
        public final String[] args;

        public CommandReceived(TelegramBot bot, MinecraftServer server, MessageReceived sourceMessage, String command, String[] args) {
            this.bot = bot;
            this.server = server;
            this.sourceMessage = sourceMessage;
            this.command = command;
            this.args = args;
        }
    }

    public static class CallbackQueryReceived extends Event {
        public final TelegramBot bot;
        public final MinecraftServer server;
        public final String callbackQueryId;
        public final String data;
        public final String userId;
        public final String userName;
        public final String chatId;
        public final int messageId;

        public CallbackQueryReceived(TelegramBot bot, MinecraftServer server, String callbackQueryId, String data,
                                     String userId, String userName, String chatId, int messageId) {
            this.bot = bot;
            this.server = server;
            this.callbackQueryId = callbackQueryId;
            this.data = data;
            this.userId = userId;
            this.userName = userName;
            this.chatId = chatId;
            this.messageId = messageId;
        }
    }
}
