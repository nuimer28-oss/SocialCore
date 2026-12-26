package net.arotik.socialcore;

import net.neoforged.neoforge.common.ModConfigSpec;

public class SocialCoreConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue DEBUG_LOGGING;
    public static final ModConfigSpec.BooleanValue USE_PROXY;
    public static final ModConfigSpec.ConfigValue<String> PROXY_TYPE;
    public static final ModConfigSpec.ConfigValue<String> PROXY_HOST;
    public static final ModConfigSpec.IntValue PROXY_PORT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("general");
        DEBUG_LOGGING = builder.comment("Выводить отладочные логи запросов в консоль").define("debugLogging", false);
        builder.pop();

        builder.push("proxy");
        USE_PROXY = builder.comment("Использовать локальный прокси для всех модулей").define("useProxy", true);
        PROXY_TYPE = builder.comment("Тип прокси: HTTP или SOCKS").define("proxyType", "HTTP");
        PROXY_HOST = builder.comment("Хост прокси").define("proxyHost", "127.0.0.1");
        PROXY_PORT = builder.comment("Порт прокси (например, 10809)").defineInRange("proxyPort", 10809, 1, 65535);
        builder.pop();

        SPEC = builder.build();
    }
}
