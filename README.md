# Svaga Life

Ретро-RPG от Svaga Games: герой растёт от твоих настоящих дел. Дизайн-документ — «Svaga Life — концепция и дизайн».

- `core/` — правила игры на чистом Kotlin (опыт, уровни, серии, задания, глава 1), с тестами.
- `app/` — Android-приложение на Jetpack Compose.

Сборка — GitHub Actions: тесты ядра, APK, релиз на GitHub (тег v1.0 пересоздаётся, номер сборки растёт).

Сайт и политика конфиденциальности — папка `docs/` (GitHub Pages): https://svagagames.github.io/Svaga-Life/

Сервер — тот же, что у Svaga Archive (`life.js`): облачное сохранение героя, друзья, босс компании.
