# SocialCore (NeoForge 1.21.1)

SocialCore — библиотека-ядро для интеграции модов Minecraft с мессенджерами (Telegram и др.). Ядро берет на себя работу с HTTP-запросами, Long Polling, проксированием трафика и парсингом обновлений, позволяя каждому зависимому моду создавать изолированных ботов со своими токенами и настройками.

Проект создан при помощи [MCreator](https://mcreator.net/). Для исправления ошибок и базового понимания структуры проекта использован ИИ Gemini Hydrogen.  

---

## 1. Подключение библиотеки в проект

### Шаг 1: Добавление `.jar` в `build.gradle`
Поместите собранный файл `socialcore-1.0.0.jar` в папку `libs/` в корне вашего проекта и добавьте в `build.gradle`:

```groovy
repositories {
    flatDir {
        dirs 'libs'
    }
}

dependencies {
    implementation name: 'socialcore-1.0.0'
}
```

### Шаг 2: Указание зависимости в `neoforge.mods.toml`
Чтобы NeoForge гарантированно загружал ядро раньше вашего мода, добавьте блок зависимости в `src/main/resources/META-INF/neoforge.mods.toml`:

```toml
[[dependencies.ваш_modid]]
    modId = "socialcore"
    type = "required"
    versionRange = "[1.0.0,)"
    ordering = "AFTER"
    side = "BOTH"
```

---

## 2. Инициализация бота

Каждый мод создает собственный экземпляр `TelegramBot` при старте сервера (`ServerStartedEvent`). Ядро автоматически остановит всех зарегистрированных ботов при выключении сервера (`ServerStoppingEvent`).

```java
import net.arotik.socialcore.telegram.api.TelegramBot;
import net.arotik.socialcore.telegram.api.TelegramConfig;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid = "ваш_modid")
public class MyTelegramHandler {
    public static TelegramBot BOT;

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        TelegramConfig config = TelegramConfig.builder("ВАШ_BOT_TOKEN")
                .defaultChat("-1001234567890", 0) // Chat ID и Topic ID (0 = основной чат)
                .autoStartPolling(true)          // Автозапуск получения сообщений
                .enableBuiltInIdCommand(true)    // Встроенный ответ бота на команду /id
                .build();

        BOT = new TelegramBot(config);
        BOT.start(event.getServer());
    }
}
```

---

## 3. Справочник методов `TelegramBot`

Все методы отправки выполняются асинхронно и не блокируют основной поток сервера (TPS).

### Текстовые сообщения и управление ими

* Отправка в чат по умолчанию (из `TelegramConfig`):
```java
BOT.sendMessage("Привет из Minecraft!");
```

* Отправка в произвольный чат и топик:
```java
BOT.sendMessage("-1001234567890", 42, "Сообщение в конкретную ветку");
```

* Отправка с разметкой (`Markdown` / `HTML`), Inline-кнопками и получением `message_id`:
```java
List<List<InlineButton>> buttons = List.of(
        List.of(
                InlineButton.callback("✅ Принять", "accept_req"),
                InlineButton.url("🌐 Сайт", "https://example.com")
        )
);

BOT.sendMessage(chatId, topicId, "*Жирный текст*", "Markdown", buttons, messageId -> {
    // Коллбэк с ID отправленного сообщения
});
```

* Редактирование и удаление сообщений:
```java
BOT.editMessageText(chatId, messageId, "Обновленный текст", "Markdown");
BOT.deleteMessage(chatId, messageId);
```

* Ответ на нажатие Inline-кнопки (убирает «часики» на кнопке в Telegram):
```java
BOT.answerCallbackQuery(callbackQueryId, "Готово!", false); // true = всплывающее окно
```

### Медиафайлы (Фото и документы)

* Отправка изображения (байты JPEG/PNG) с получением `file_id`:
```java
BOT.sendPhoto(imageBytes, "Подпись к фото", fileId -> {
    // fileId загруженного на серверы Telegram изображения
});
```

* Отправка произвольного файла/документа:
```java
BOT.sendDocument(chatId, topicId, fileBytes, "log.txt", "Лог сервера", null);
```

* Скачивание файлов из Telegram (вызывать из асинхронного потока):
```java
byte[] rawFile = BOT.downloadRawBytes(fileId);
byte[] compressedPng = BOT.downloadCompressedImage(fileId, 300); // Сжатие до 300px по большей стороне
```

### Прямые запросы к Bot API

Для нестандартных методов Telegram API (опросы, бан участников, закрепление сообщений):
```java
String jsonResponse = BOT.executeGet("getChat?chat_id=-1001234567890");
String postResponse = BOT.executePostJson("pinChatMessage", "{\"chat_id\":\"-1001234567890\",\"message_id\":15}");
```

---

## 4. Обработка входящих событий

Все события публикуются на стандартной шине `NeoForge.EVENT_BUS`.

Важно: поскольку на сервере может работать несколько ботов от разных модов, в каждом обработчике обязательно проверяйте `if (event.bot != MyTelegramHandler.BOT) return;`.

### 1. Входящее сообщение (`TelegramEvents.MessageReceived`)
Срабатывает при получении текста, фото, стикера, документа или голосового сообщения.

```java
@SubscribeEvent
public static void onMessage(TelegramEvents.MessageReceived event) {
    if (event.bot != MyTelegramHandler.BOT) return;
    if (!event.isDefaultChat()) return; // Фильтр по defaultChatId и defaultTopicId из конфига

    String author = event.senderName;
    String text = event.text;

    if (event.photoFileId != null) {
        // К сообщению прикреплено фото
    }
    if (event.stickerFileId != null) {
        // Прислан стикер (передается file_id превью или самого стикера)
    }
    if (event.replyAuthor != null) {
        // Сообщение является ответом на другое сообщение (event.replyAuthor, event.replyText)
    }
}
```

### 2. Команда бота (`TelegramEvents.CommandReceived`)
Автоматически срабатывает, если сообщение начинается со слеша `/` (например, `/link Steve 1234`).

```java
@SubscribeEvent
public static void onCommand(TelegramEvents.CommandReceived event) {
    if (event.bot != MyTelegramHandler.BOT) return;

    if (event.command.equals("link") && event.args.length >= 2) {
        String nickname = event.args[0];
        String code = event.args[1];
        // Логика привязки аккаунта
    }
}
```

### 3. Нажатие на Inline-кнопку (`TelegramEvents.CallbackQueryReceived`)

```java
@SubscribeEvent
public static void onButtonClick(TelegramEvents.CallbackQueryReceived event) {
    if (event.bot != MyTelegramHandler.BOT) return;

    if (event.data.equals("accept_req")) {
        event.bot.answerCallbackQuery(event.callbackQueryId, "Заявка принята", false);
        event.bot.editMessageText(event.chatId, event.messageId, "Обработано: " + event.userName, null);
    }
}
```

---

## 5. Конфигурация ядра (`config/socialcore-common.toml`)

Ядро не хранит токены ботов, но предоставляет общие сетевые настройки прокси для всех модулей:

```toml
[general]
    # Выводить отладочные логи запросов в консоль
    debugLogging = false

[proxy]
    # Использовать локальный прокси для доступа к API
    useProxy = true
    # Тип прокси: HTTP или SOCKS
    proxyType = "HTTP"
    # Хост и порт прокси-клиента
    proxyHost = "127.0.0.1"
    proxyPort = 10809
```
