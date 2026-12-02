<div align="center">

# 🔑 Қонақүй Pro — система управления отелем

**Офлайн-PMS для мини-отелей и гостевых домов: шахматка, брони, касса, персонал, PDF-счета, Google-карта**

[APK](Қонақүй.apk) · [Пример PDF-счёта](скрины/pro_invoice_sample.pdf) · [Презентация](https://hotel-deck.vercel.app) · [Word-отчёт](Топтық_жұмыс_Қонақүй_ЖИТ-31_жаңартылған.docx) · [Видео](Қонақүй_видео.mp4)

[![Platform](https://img.shields.io/badge/platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Language](https://img.shields.io/badge/language-Java-007396?style=flat-square&logo=openjdk&logoColor=white)](https://docs.oracle.com/javase/)
[![Database](https://img.shields.io/badge/database-SQLite%20v4-003B57?style=flat-square&logo=sqlite&logoColor=white)](https://www.sqlite.org)
[![minSdk](https://img.shields.io/badge/minSdk-24-blue?style=flat-square)](https://developer.android.com)
[![Version](https://img.shields.io/badge/version-4.0%20Pro-C9A96E?style=flat-square)](Қонақүй.apk)

Групповая работа · ЕНУ им. Л.Н. Гумилёва · группа **ЖИТ-31**
Дисциплина «Мобильді құрылғыларды программалау»

</div>

---

## О продукте

Маленькие отели в Казахстане до сих пор ведут брони в тетради или Excel: двойные брони, потерянные предоплаты, никто не знает реальную загрузку. Облачные PMS стоят дорого и требуют интернета.

**Қонақүй Pro** — полноценная система управления отелем, которая работает полностью на телефоне администратора: без сервера, без абонентской платы, без интернета (кроме карты). Интерфейс на казахском, деньги в тенге, оплата наличными, картой и **Kaspi**.

<div align="center">

| Главный экран | Календарь броней | Ресепшн «Сегодня» |
|:---:|:---:|:---:|
| <img src="скрины/pro_main.jpg" width="230"> | <img src="скрины/pro_calendar.jpg" width="230"> | <img src="скрины/pro_today.jpg" width="230"> |
| **Касса и прибыль** | **Google-карта** | **KPI владельца** |
| <img src="скрины/pro_cash.jpg" width="230"> | <img src="скрины/pro_map.jpg" width="230"> | <img src="скрины/pro_kpi.jpg" width="230"> |

</div>

---

## Возможности

### Брони без ошибок
| | Функция | Как работает |
|:---:|---|---|
| 🛡️ | **Запрет двойной брони** | у каждой брони интервал `[заезд, выезд)`; пересечение проверяется SQL-запросом внутри транзакции, кнопка «Бронировать» гаснет, приложение предлагает **ближайшую свободную дату** |
| 📅 | **Календарь-шахматка** | все номера × 14 дней на `Canvas`; полосы по статусу, отметка долга, свайп на неделю, тап по пустой клетке создаёт бронь на эту дату |
| 🔎 | **Поиск свободных номеров** | даты + число гостей → номера, где никто не живёт, с полной ценой за проживание; пресеты «Сегодня», «Выходные», «Неделя» |
| 🔁 | **Жизненный цикл** | забронирован → заселён → выехал, или отмена; продление с проверкой следующего гостя; «не приехали» (no-show) |
| 💸 | **Динамическая цена** | наценка на ночи пт/сб, скидка за длительное проживание, **промокоды** с лимитом использований, завтрак и трансфер |

### Работа ресепшна
| | Функция | |
|:---:|---|---|
| ☀️ | **«Бүгін» — рабочий стол дня** | загрузка, заезды/выезды/в отеле, заселение и выселение в один тап, предупреждение «номер не убран» |
| 🧾 | **Счёт гостя (folio)** | минибар, SPA, прачечная, поздний выезд, такси… добавляются в бронь одним тапом |
| 💳 | **Оплата частями** | наличные / карта / Kaspi, прогресс оплаты, выезд «с расчётом» или «в долг» |
| 📄 | **PDF-счёт** | A4 в фирменном стиле с QR-кодом, разбивкой по услугам, отправка в WhatsApp/почту |
| 🎫 | **QR-ваучер** | гость показывает код при заезде; в коде номер брони, комната и даты |
| 🧹 | **Уборка (housekeeping)** | после выезда номер сам становится «грязным», горничная отмечает «чисто», номера «в ремонте» не продаются |
| 👥 | **База гостей (CRM)** | визиты, ночи, сумма, VIP-метка, звонок и персональное предложение в мессенджер |

### Для владельца
| | Функция | |
|:---:|---|---|
| 💰 | **Касса** | приход по способам оплаты, расходы по категориям, прибыль за день/неделю/месяц, Z-отчёт |
| 📈 | **KPI отеля** | Occupancy, ADR, RevPAR, средняя длительность, прогноз загрузки на 14 дней, выручка по месяцам и категориям |
| 🧑‍💼 | **Персонал и роли** | владелец, ресепшн (без финансов), горничная (только уборка), клиент; управление аккаунтами |
| 🗺️ | **Google-карта** | встроенная карта отеля, маршрут, «открыть в Google Maps», места рядом (аэропорт, рестораны, аптека…) |
| 🔔 | **Утренняя сводка** | уведомление в 08:00: кто заезжает, кто выезжает, сколько номеров ждут уборки |
| 📱 | **Виджет** | загрузка, свободные номера и заезды прямо на рабочем столе |
| ⚙️ | **Настройки** | название, адрес, координаты, цены услуг, скидки, сезонное изменение всех цен на ±%, промокоды |
| 💾 | **Резервная копия** | копия базы в файл и восстановление, экспорт CSV |

### Для гостя (роль «клиент»)
Поиск свободных номеров по датам, бронирование с промокодом и предоплатой, свои брони с QR-ваучером, отмена до заезда, карта и звонок в отель, 3D-модель здания.

---

## Демо-аккаунты

| Логин | Пароль | Роль | Что видит |
|---|---|---|---|
| `admin` | `admin123` | владелец | всё: касса, KPI, персонал, настройки, удаление |
| `reception` | `reception123` | ресепшн | брони, заселение, оплата, гости, уборка, календарь |
| `maid` | `maid123` | горничная | только список уборки |
| `client` | `client123` | клиент | поиск, бронь, свои брони и ваучеры |

Демо-база строится относительно сегодняшней даты: в любой день есть гости в отеле, заезды, выезды, история за 45 дней и будущие брони, поэтому календарь и KPI всегда «живые».

---

## Соответствие силабусу МКР 3311

Учебные требования по-прежнему закрыты — коммерческие функции построены поверх них.

| Неделя | Тема | Где в проекте |
|:---:|---|---|
| 1 | Структура Android, эмулятор | проект Android Studio, проверка на AVD |
| 2 | Архитектура приложения | три слоя: модели, `DbHelper`, интерфейс |
| 3 | Жизненный цикл Activity, TextView, EditText, Button | `onCreate/onStart/onPause/onStop/onDestroy` пишутся в LogCat |
| 4 | Toast, CheckBox, ToggleButton, RadioButton, DatePicker, TimePicker, SeekBar | диалог брони `BookingDialog` |
| 5 | Адаптеры и списки | `RoomAdapter`, `BookingAdapter`, `ListView` с заголовками |
| 6 | Меню и подменю | `main_menu.xml`, подменю «Деректер», меню зависит от роли |
| 7 | Manifest, Intent, передача данных, сериализация | `Room`, `Booking`, `User` — `Serializable`; даты брони передаются через `Intent` |
| 8 | Диалоги | `AlertDialog`, `DatePickerDialog`, `TimePickerDialog`, `NumberPicker` |
| 9 | Фрагменты | статистика: `StatsKpiFragment`, `StatsOverviewFragment`, `StatsCategoriesFragment`, `StatsRevenueFragment` |
| 10 | SQLite: подключение, сохранение | 7 таблиц, миграции v1 → v2 → v3 → v4 без потери данных |
| 11 | update, delete, query, фильтр, сортировка, группировка | `DbHelper`: `GROUP BY`, `JOIN`, `NOT EXISTS`, `julianday()`, транзакции |
| 12 | Мультимедиа и анимация | анимации, `ToneGenerator`, видео в `VideoActivity` |
| 13 | Работа с файлами | CSV-отчёт, PDF-счёт (`PdfDocument`), резервная копия базы, `FileProvider` |
| 14 | 2D-графика | `TimelineView` (календарь), `ForecastView`, `StripChartView` на `Canvas` |
| 15 | 3D-графика | `Hotel3DActivity`, `Hotel3DRenderer` (OpenGL ES 2.0) |
| БӨЖ | Сервисы, `BroadcastReceiver` | `MorningDigest` (AlarmManager + `BOOT_COMPLETED`), виджет `OccupancyWidget` |

---

## Схема базы данных

База `hotel.db`, версия 4. Обновление со старых версий проходит через `onUpgrade` по шагам, данные сохраняются (старые оплаты переносятся в кассу).

```mermaid
erDiagram
    rooms ||--o{ bookings : "1 : N"
    bookings ||--o{ charges : "услуги"
    bookings ||--o{ payments : "оплаты"
    users ||--o{ bookings : "клиент"
    rooms {
        INTEGER _id PK
        TEXT number "UNIQUE"
        TEXT category
        INTEGER floor
        INTEGER beds
        INTEGER price "тг / ночь"
        TEXT hk "clean | dirty | repair"
    }
    bookings {
        INTEGER _id PK
        INTEGER room_id FK
        TEXT guest
        TEXT phone
        TEXT checkin "YYYY-MM-DD"
        TEXT checkout "не включительно"
        TEXT status "booked | in | out | cancel"
        INTEGER cost "итог"
        INTEGER paid
        INTEGER extras
        INTEGER discount
        TEXT promo
    }
    charges {
        INTEGER _id PK
        INTEGER booking_id FK
        TEXT title
        INTEGER amount
    }
    payments {
        INTEGER _id PK
        INTEGER booking_id FK
        INTEGER amount
        TEXT method "наличные | карта | Kaspi"
        TEXT date
    }
    expenses {
        INTEGER _id PK
        TEXT title
        TEXT category
        INTEGER amount
        TEXT date
    }
    promos {
        TEXT code PK
        INTEGER pct
        INTEGER uses
        INTEGER max_uses
    }
    users {
        INTEGER _id PK
        TEXT username "UNIQUE"
        TEXT pass "SHA-256"
        TEXT role "admin | reception | maid | client"
    }
```

## Ключевые запросы

```sql
-- номер занят, если интервалы пересекаются (выезд одного = заезд другого — не конфликт)
SELECT ... FROM bookings b
WHERE b.room_id = ? AND b.status IN ('booked','in')
  AND b.checkin < :checkout AND b.checkout > :checkin;

-- свободные номера на даты
SELECT * FROM rooms
WHERE beds >= ? AND hk <> 'repair'
  AND NOT EXISTS (SELECT 1 FROM bookings b WHERE b.room_id = rooms._id
                  AND b.status IN ('booked','in')
                  AND b.checkin < :checkout AND b.checkout > :checkin)
ORDER BY price;

-- проданные номеро-ночи в периоде (для Occupancy и RevPAR)
SELECT SUM(MAX(0, MIN(julianday(checkout), julianday(:to))
                - MAX(julianday(checkin),  julianday(:from))))
FROM bookings WHERE status <> 'cancel';
```

---

## Структура проекта

```
Hotel/app/src/main/java/com/example/hotel/
├── Модели           Room, Booking, User, Pricing, Dates, Prefs
├── Данные           DbHelper (7 таблиц, миграции, все SQL-запросы)
├── Ресепшн          TodayActivity, CalendarActivity + TimelineView, BookingActivity,
│                    BookingDialog, AvailabilityActivity, HousekeepingActivity, GuestsActivity
├── Владелец         CashActivity, StatsActivity + 4 фрагмента, StaffActivity, SettingsActivity
├── Гость            MyBookingsActivity, HotelMapActivity (Google-карта), Hotel3DActivity
├── Документы        Documents (PDF-счёт, QR через ZXing)
├── Фон              MorningDigest (утренняя сводка), OccupancyWidget (виджет)
└── UI-кирпичи       Screen, Ui, StatsViews, ForecastView, StripChartView
```

Дизайн: почти чёрный фон, золото «шампань», текст цвета слоновой кости, заголовки с засечками, золотые «eyebrow»-подписи разделов. Все цвета — токены в `res/values/colors.xml`.

---

## Сборка и запуск

```bash
cd Hotel
./gradlew assembleDebug
```

APK: `Hotel/app/build/outputs/apk/debug/`. Готовая сборка — [`Қонақүй.apk`](Қонақүй.apk) в корне.

| Параметр | Значение |
|---|---|
| minSdk / targetSdk | 24 / 37 |
| Язык | Java 11 |
| Зависимости | AppCompat, Material 3, ConstraintLayout, ZXing core (QR) |
| Google-карта | встраиваемая карта в `WebView`, API-ключ не нужен; маршрут и места рядом открываются в Google Maps |
| Сеть | нужна только для карты; всё остальное офлайн |

---

## Тестирование

| Набор | Где | Что проверяет | Результат |
|---|---|---|:---:|
| `DatesTest` (7) | JVM | арифметика дат, полуинтервал `[заезд, выезд)`, долг, код брони | ✅ |
| `BookingRulesTest` (8) | эмулятор, реальная SQLite | запрет пересечений, отмена освобождает номер, поиск свободных, ближайшая свободная дата, продление до следующего гостя, промокод, услуги в счёте, оплата не больше долга, выезд → «грязный» | ✅ |

```bash
./gradlew connectedDebugAndroidTest
```

Ручная проверка на эмуляторе Pixel 6 (API 36): вход под всеми ролями, бронь через календарь с конфликтом и выбором ближайшей даты, заселение, оплата Kaspi, услуги, PDF-счёт, касса, KPI, карта, горничная видит только уборку.

> Если путь к проекту содержит кириллицу, Gradle-задача `test` на Windows может не находить классы — это известная проблема тест-раннера; инструментальные тесты и сборка работают.

---

## Состав репозитория

| Файл | Описание |
|---|---|
| [`Hotel/`](Hotel) | исходный код Android-проекта |
| [`скрины/`](скрины) | скриншоты: `pro_*` — версия 4.0 Pro, `new_*` и `01–25` — прежние версии; `pro_invoice_sample.pdf` — пример счёта |
| [`Қонақүй.apk`](Қонақүй.apk) | собранный APK 4.0 Pro (debug) |
| [`Топтық_жұмыс_Қонақүй_ЖИТ-31.docx`](Топтық_жұмыс_Қонақүй_ЖИТ-31.docx) | отчёт: листинги, разбор кода, тесты, 32 контрольных вопроса |
| [`Қонақүй_презентация.html`](Қонақүй_презентация.html) | презентация для защиты: один HTML-файл с анимациями, листается стрелками и пробелом |

---

## Команда

<div align="center">

| | Участник | Зона ответственности |
|:---:|---|---|
| 🗄️ | **Сәбит Абзал** | Проектирование таблиц, класс `DbHelper`, все SQL-запросы, `GROUP BY` и `JOIN`, архитектура |
| 🎨 | **Сатар Ақтоты** | Интерфейс: 10 макетов, Toolbar и меню, адаптеры `ListView`, диалоги, экран статистики |
| 🧪 | **Саяхмет Жайық** | Логика бронирования и расчётов, валидация ввода, LogCat, тестирование, материалы отчёта |

</div>

---

<div align="center">

**ЖИТ-31 · 2026** · Назарларыңызға рақмет! 🎓

</div>
