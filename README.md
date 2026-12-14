# MD05_SS18_Ex03 — Custom Appender bắn cảnh báo ERROR lên Discord/Slack

## 1. Mục tiêu & Giải pháp
Xây dựng [`DiscordAppender`](./src/main/java/com/storex/ss18ex03/logging/DiscordAppender.java) kế thừa `AppenderBase<ILoggingEvent>` để tự động gửi cảnh báo real-time khi phát sinh log mức `ERROR`:
- Chỉ kích hoạt khi `eventObject.getLevel().levelInt >= Level.ERROR_INT` và biến môi trường `DISCORD_WEBHOOK_URL` đã được cấu hình (không hardcode webhook secret trong repo).
- Sử dụng `java.net.http.HttpClient` gửi JSON Embed màu đỏ (`"color": 15158332`) kèm thông tin `Logger`, `Thread`, nội dung lỗi và `Exception` stacktrace.
- Bọc bên trong `AsyncAppender` (`ASYNC_DISCORD`, `neverBlock=true`) trong [`src/main/resources/logback-spring.xml`](./src/main/resources/logback-spring.xml) để việc gọi HTTP Webhook không làm chậm luồng xử lý request chính.

## 2. Hướng dẫn chạy & Kiểm thử
```bash
# 1. Chạy test tự động (dùng JDK HttpServer cục bộ kiểm tra payload JSON khi gặp ERROR)
./gradlew test

# 2. Chạy ứng dụng với Discord Webhook thật
export DISCORD_WEBHOOK_URL="https://discord.com/api/webhooks/<your-id>/<your-token>"
./gradlew bootRun

# 3. Giả lập lỗi DB để kích hoạt log.error(...)
curl -i http://localhost:8080/api/db/simulate-error
```

## 3. Payload JSON gửi tới Discord
```json
{
  "content": "**[ERROR]** `storex-alert-service`: Lỗi DB",
  "embeds": [
    {
      "title": "[ERROR] storex-alert-service",
      "description": "Lỗi DB",
      "color": 15158332,
      "fields": [
        { "name": "Logger", "value": "com.storex.ss18ex03.controller.DatabaseAlertController", "inline": true },
        { "name": "Thread", "value": "http-nio-8080-exec-1", "inline": true },
        { "name": "Exception", "value": "```java.lang.IllegalStateException: Connection refused...```", "inline": false }
      ]
    }
  ]
}
```

## 4. Kết quả kiểm chứng
`DiscordAppenderTest` xác nhận: log `INFO` không gửi webhook (`0` request); log `ERROR` gửi đúng `1` HTTP `POST` (`application/json`) chứa Embed đỏ `color: 15158332` và chi tiết Exception (`BUILD SUCCESSFUL`).
