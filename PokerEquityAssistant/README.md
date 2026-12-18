# Poker Equity Assistant

## Cấu trúc
```
PokerEquityAssistant/
├─ settings.gradle.kts / build.gradle.kts
└─ poker-engine/                 ← GIAI ĐOẠN 1 (Kotlin thuần, không phụ thuộc Android)
   └─ src/main/kotlin/com/pokerassistant/engine/
      ├─ Cards.kt                 mã hoá/parse lá bài
      ├─ HandEvaluator.kt         chấm điểm 2–7 lá, không cấp phát bộ nhớ
      ├─ HandRange.kt             parser range "77+, ATs+, KQo"
      ├─ EquityCalculator.kt      Monte Carlo đa luồng: thắng/hòa/thua, sai số 95%
      ├─ ImprovementCalculator.kt xác suất cải thiện ở Turn/River (liệt kê chính xác)
      ├─ Pipeline.kt              GameState, AnalysisPipeline, ScenarioSimulator (dữ liệu giả)
      └─ Demo.kt                  chạy thử
   Các giai đoạn sau sẽ thêm:  :vision (OpenCV), :app (MediaProjection + overlay + UI)
```

## Chạy thử & test (cần JDK 17 + Gradle)
```
gradle wrapper            # chạy 1 lần để sinh ./gradlew
./gradlew :poker-engine:test
./gradlew :poker-engine:run
```
Hoặc mở thư mục bằng Android Studio (Open → chọn thư mục gốc) và bấm Run ở `Demo.kt`.
