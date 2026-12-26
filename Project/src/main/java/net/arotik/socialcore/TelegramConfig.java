package net.arotik.socialcore.telegram.api;

public class TelegramConfig {
    private final String botToken;
    private final String defaultChatId;
    private final int defaultTopicId;
    private final boolean autoStartPolling;
    private final boolean builtInIdCommand;

    public TelegramConfig(String botToken, String defaultChatId, int defaultTopicId, boolean autoStartPolling, boolean builtInIdCommand) {
        this.botToken = botToken;
        this.defaultChatId = defaultChatId != null ? defaultChatId : "";
        this.defaultTopicId = defaultTopicId;
        this.autoStartPolling = autoStartPolling;
        this.builtInIdCommand = builtInIdCommand;
    }

    public TelegramConfig(String botToken, String defaultChatId, int defaultTopicId) {
        this(botToken, defaultChatId, defaultTopicId, true, true);
    }

    public TelegramConfig(String botToken) {
        this(botToken, "", 0, true, true);
    }

    public String getBotToken() { return botToken; }
    public String getDefaultChatId() { return defaultChatId; }
    public int getDefaultTopicId() { return defaultTopicId; }
    public boolean isAutoStartPolling() { return autoStartPolling; }
    public boolean isBuiltInIdCommand() { return builtInIdCommand; }

    public static Builder builder(String botToken) {
        return new Builder(botToken);
    }

    public static class Builder {
        private final String botToken;
        private String defaultChatId = "";
        private int defaultTopicId = 0;
        private boolean autoStartPolling = true;
        private boolean builtInIdCommand = true;

        public Builder(String botToken) {
            this.botToken = botToken;
        }

        public Builder defaultChat(String chatId, int topicId) {
            this.defaultChatId = chatId;
            this.defaultTopicId = topicId;
            return this;
        }

        public Builder autoStartPolling(boolean autoStart) {
            this.autoStartPolling = autoStart;
            return this;
        }

        public Builder enableBuiltInIdCommand(boolean enable) {
            this.builtInIdCommand = enable;
            return this;
        }

        public TelegramConfig build() {
            return new TelegramConfig(botToken, defaultChatId, defaultTopicId, autoStartPolling, builtInIdCommand);
        }
    }
}
