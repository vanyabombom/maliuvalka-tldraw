# Малювалка (tldraw-style Canvas Editor)

Зручний Android-графічний редактор на **Kotlin + Jetpack Compose**, максимально наближений за інтерфейсом, жестами та інструментами до **[tldraw.com](https://www.tldraw.com/)**.

---

## Скріншоти додатку

> Реальні скріншоти з запущеного додатку на емуляторі **Pixel 7 (Android 15)**.

| Нескінченне полотно (Light) | Панель стилів (Style Panel) | Виділення та дії з фігурою |
| :---: | :---: | :---: |
| ![Полотно](screenshots/01_canvas_starter.png) | ![Панель стилів](screenshots/02_style_panel_open.png) | ![Виділення](screenshots/03_selection_and_actions.png) |

| Вибір геометричних фігур | Темне полотно (Dark Mode) |
| :---: | :---: |
| ![Фігури](screenshots/04_geo_picker.png) | ![Темна тема](screenshots/05_dark_canvas_mode.png) |

---

## Інструменти та можливості (як у tldraw)

- **Нескінченне полотно з сіткою точок (`InteractiveCanvas` + `CanvasRenderer`):**
  - Адаптивна сітка точок, яка автоматично масштабується при зумі.
  - Переміщення та масштабування двома пальцями (*pinch-to-zoom* & *two-finger pan*) у будь-якому режимі, або одним пальцем інструментом **Рука**.
  - Кнопки масштабування внизу зліва (`-`, `145%` авто-фокус по контенту, `+`).
- **Нижня плаваюча панель інструментів (`TldrawToolDock`):**
  - **Вибір (Select):** виділення елементів синьою рамкою `#2F80ED`, перетягування, зміна розміру за 4 кутові маркери, подвійний тап по тексту/стікеру/фігурі для редагування тексту, верхня міні-панель дій (*Редагувати, Дублювати, На передній план, На задній план, Видалити*).
  - **Рука (Hand):** панорамування полотна одним пальцем.
  - **Олівець (Draw):** плавне векторне малювання зі згладжуванням кривими Безьє (`quadraticTo`).
  - **Маркер (Highlighter):** напівпрозорий широкий маркер для виділення.
  - **Гумка (Eraser):** стирання торканням або проведенням пальцем із підсвіткою об'єктів.
  - **Стрілка (Arrow)** та **Лінія (Line):** з підтримкою пунктирного та точкового штрихів.
  - **Фігура (Geo):** спливаюча панель вибору форми — **Прямокутник, Еліпс, Ромб, Трикутник, Зірка** + підпис усередині фігури.
  - **Текст (Text)** та **Стікер (Sticky Note):** пастельні стікери з тінню та редагованим текстом.
- **Права плаваюча панель стилів (`TldrawStylePanel`):**
  - 10 фірмових кольорів `tldraw` (автоматична адаптація чорного чорнила у темній темі).
  - Заливка фігур (*Пусто / Напів / Повна*), тип лінії (*Лінія / Штрих / Точки*), розмір (*S / M / L / XL*) та прозорість (*20%–100%*).
  - Якщо виділено об'єкт, зміна стилю миттєво оновлює його на полотні.
- **Історія, збереження та експорт:**
  - **Undo / Redo** (до 40 кроків).
  - Автоматичне локальне збереження стану полотна у JSON (`filesDir/maliuvalka_canvas.json`).
  - **Експорт у PNG (`CanvasExporter`):** збереження в Галерею (`Pictures/Maliuvalka`) через `MediaStore` або миттєве надсилання через Android Share (`FileProvider`).

---

## Структура проєкту

```text
app/src/main/java/com/example/newproj/
├── MainActivity.kt
├── model/
│   ├── CanvasModels.kt
│   └── ShapeGeometry.kt
├── state/
│   ├── CanvasPersistence.kt
│   └── EditorViewModel.kt
├── export/
│   └── CanvasExporter.kt
└── ui/
    ├── canvas/
    │   ├── CanvasRenderer.kt
    │   └── InteractiveCanvas.kt
    ├── components/
    │   ├── TextEditDialog.kt
    │   ├── TldrawChrome.kt
    │   ├── TldrawStylePanel.kt
    │   └── TldrawToolDock.kt
    ├── screens/
    │   └── MaliuvalkaScreen.kt
    └── theme/
        ├── Color.kt
        ├── Theme.kt
        └── Type.kt
```

---

## Збірка та тестування

- Збірка Debug APK та модульні тести (`ShapeGeometryTest`):
  ```bash
  ./gradlew testDebugUnitTest assembleDebug
  ```
- Інструментальні тести серіалізації та PNG-експорту (`CanvasPersistenceAndExportTest`):
  ```bash
  ./gradlew connectedDebugAndroidTest
  ```
