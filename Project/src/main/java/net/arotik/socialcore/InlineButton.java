package net.arotik.socialcore.telegram.api;

public record InlineButton(String text, String callbackData, String url) {
    public static InlineButton callback(String text, String callbackData) {
        return new InlineButton(text, callbackData, null);
    }

    public static InlineButton url(String text, String url) {
        return new InlineButton(text, null, url);
    }
}
