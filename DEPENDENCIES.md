# Проверенные зависимости

Версии сохранены из одобренной рабочей сборки. SHA-256 фиксируют включённые JAR; Gradle-зависимости разрешаются по указанным координатам.

| Файл | SHA-256 |
| --- | --- |
| app/libs/commonmark-0.24.0.jar | `679338e0b7fc15c02d275d598654b01a149893bc28a87992e90123c8d06af25b` |
| app/libs/commonmark-ext-gfm-strikethrough-0.24.0.jar | `7385cb637f04dc4cbda4ddca9c2fcd2af7ac536a50e4c8d2c77f4748bb14bf41` |
| app/libs/commonmark-ext-gfm-tables-0.24.0.jar | `b54dc332f931e6d07c2766144c087b08f3693677e368151a67020b4e95bb4b99` |
| app/libs/commonmark-ext-task-list-items-0.24.0.jar | `9705b53140c68f63136f183e6c90c834e376ae0780e84800f9ec2ea49ecab984` |
| app/libs/junrar-8.1.2.jar | `6f8204a7fa257af3fb127d0d71176bc5f55d9a572fc576d02d67bf79def19b15` |
| app/libs/slf4j-api-2.0.17.jar | `7b751d952061954d5abfed7181c1f645d336091b679891591d63329c622eb832` |
| qa/test-libs/hamcrest-core-1.3.jar | `66fdef91e9739348df7a096aa384a5685f4e875584cce89386a7a47251c4d8e9` |
| qa/test-libs/junit-4.13.2.jar | `8e495b634469d64fb8acfa3495a065cbacc8a0fff55ce1e31007be4c16dc57d3` |

AndroidX: `androidx.window:window-java:1.5.1`, `androidx.core:core:1.13.1`. Kotlin stdlib закреплена на `2.1.21`. Gradle 8.11.1, AGP 8.9.1.
Лицензии библиотек находятся в assets/licenses и META-INF включённых JAR. JUnit используется только локальными тестами и не входит в release APK.
