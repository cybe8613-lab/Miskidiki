# Miskidiki (Purpur 1.21.11) — валюта «Мискидики ❖»

## Сборка
Нужны Java 21 и Maven:  `mvn clean package`
Получишь:
- `plugin/target/Miskidiki-1.0.0.jar` → в `plugins/`
- `expansion/target/Expansion-miskidiki.jar` → в `plugins/PlaceholderAPI/expansions/`, затем `/papi reload`

Без Maven: залей папку на GitHub — workflow `.github/workflows/build.yml` соберёт оба джара (Actions → Artifacts).

## Команды (/mis, алиасы /miskidiki, /misk)
look [ник] · pay <ник> <сумма> · top [стр] · give|add <ник> <сумма> · take <ник> <сумма> ·
set <ник> <сумма> · reset <ник> · giveall <сумма> · reload · help

Права: miskidiki.look / look.others / pay / top (всем), give / giveall / take / set / reset / reload (op).

## Плейсхолдеры (%miskidiki_...%)
balance, balance_formatted, balance_short, rank, symbol, name,
top_<N>_name, top_<N>_value, top_<N>_value_formatted, top_<N>_value_short

Данные: SQLite `plugins/Miskidiki/data.db`. Тексты и символ — `config.yml`.
