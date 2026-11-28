# Svaga Life

Ретро-RPG от Svaga Games: герой растёт от твоих настоящих дел. Дизайн-документ — «Svaga Life — концепция и дизайн».

- `core/` — правила игры на чистом Kotlin (опыт, уровни, серии, задания, глава 1), с тестами.
- `app/` — Android-приложение на Jetpack Compose.

Сборка — GitHub Actions: тесты ядра, APK, релиз на GitHub (тег v1.0 пересоздаётся, номер сборки растёт).

Сайт и политика конфиденциальности: https://svagagames.github.io/svaga-archive/life/ (лежат в репозитории svaga-archive, папка docs/life; папка docs/ здесь — исходник)

Сервер — тот же, что у Svaga Archive (`life.js`): облачное сохранение героя, друзья, босс компании.
