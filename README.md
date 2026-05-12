# 🤖 TensorFlow Lite Rice Stock Prediction

**Aplikasi prediksi stok beras berbasis Machine Learning menggunakan TensorFlow Lite di Android**

Proyek pembelajaran ini mendemonstrasikan integrasi TensorFlow Lite untuk inferensi model machine learning langsung di device Android, dengan optimisasi GPU untuk performa maksimal.

---

## ✨ Fitur Utama

- 🎯 **Real-time Prediction**: Prediksi stok beras berdasarkan input nilai penjualan
- ⚡ **GPU Acceleration**: Otomatis mendeteksi dan menggunakan GPU delegate jika device support
- 📱 **Modern UI**: Menggunakan View Binding untuk akses view yang type-safe
- 🔄 **Callback-based Architecture**: Desain asynchronous untuk smooth UI experience
- 🛡️ **Resource Management**: Proper cleanup native memory dan interpreter
- 📊 **Edge-to-Edge Display**: Support layout modern dengan WindowInsets handling

---

## 🛠️ Teknologi yang Digunakan

### **Kotlin & Android**
- **Kotlin**: Bahasa programming utama
- **AndroidX AppCompat**: Compatibility library untuk Android API
- **View Binding**: Type-safe view reference tanpa findViewById()
- **Window Insets**: Modern edge-to-edge display handling

### **TensorFlow Lite**
- **TensorFlow Lite Interpreter**: Runtime untuk menjalankan model
- **Google Play Services TfLite**: Managed TensorFlow Lite integration
- **GPU Delegate**: Hardware acceleration menggunakan GPU device

### **Architecture Pattern**
- **Helper Pattern**: Separasi logic ML ke `PredictionHelper` class
- **Callback Pattern**: Async result dan error handling
- **Lifecycle Management**: Proper resource cleanup di onDestroy()

---

## 📚 Pelajaran Penting (Key Takeaways)

### **1. GPU Delegation vs CPU Execution**
```
Konsep: TensorFlow Lite bisa berjalan di CPU atau GPU
├─ CPU: Selalu tersedia, namun lebih lambat
└─ GPU: Lebih cepat tapi tidak semua device support
   
Implementasi:
• Gunakan TfLiteGpu.isGpuDelegateAvailable() untuk detect GPU support
• Tambahkan GpuDelegateFactory() hanya jika GPU available
• GPU fallback ke CPU jika ada operasi yang tidak support
• GPU lebih efisien untuk model besar dan batch inference
```

**Kapan gunakan GPU?**
- ✅ Model besar (>10MB)
- ✅ Frequent inference (real-time)
- ✅ Device support GPU (mayoritas smartphone modern)

---

### **2. Memory Mapping untuk Model Loading**
```
Konsep: Efisiensi membaca file besar tanpa load ke heap
├─ Naive approach: File.readBytes() → Load seluruh file ke memory
└─ Smart approach: FileChannel.map() → Virtual memory mapping

FileChannel.MapMode.READ_ONLY:
• Hanya mapping region file yang dibutuhkan
• Menggunakan OS virtual memory, bukan Java heap
• Mencegah OutOfMemoryException untuk model besar
• Direct buffer access untuk TensorFlow Lite interpreter
```

**Mengapa penting?**
- Model `rice_stock.tflite` bisa ukuran 50MB+
- Memory mapping hanya mengalokasikan virtual memory, bukan physical RAM
- TensorFlow Lite memerlukan direct ByteBuffer access

---

### **3. Native Resource Cleanup (Critical!)**
```
Konsep: TensorFlow Lite interpreter menggunakan C++ native code
├─ Java GC: Otomatis cleanup managed memory
└─ Native Memory: TIDAK otomatis cleanup, perlu explisit close()

Lifecycle:
1. interpreter?.close() → Release native memory ke OS
2. onDestroy() → Activity destroyed, panggil close()
3. Tanpa close() → Native memory leak, device slowdown

Contoh memory leak:
// ❌ SALAH - Tanpa close
fun onCreate() {
    interpreter = InterpreterApi.create(model, options)
}

// ✅ BENAR - Dengan cleanup
fun onDestroy() {
    interpreter?.close() // Free native memory!
}
```

**Impact:**
- Repeated create tanpa close = memory jam penuh
- Device bisa hang atau crash
- Battery drain karena GC overhead

---

### **4. Async Task Pattern untuk Initialization**
```
Konsep: Operasi blocking harus async agar tidak freeze UI
├─ Synchronous: Langsung call → Main thread freeze → ANR
└─ Asynchronous: Task → Callback → Smooth UI

Alur di PredictionHelper:
TfLiteGpu.isGpuDelegateAvailable(context)
  ↓
.onSuccessTask { gpuAvailable → 
  TfLite.initialize(context, options)  // Async operation
}
  ↓
.addOnSuccessListener {
  loadLocalModel()  // Callback setelah berhasil
}
  ↓
.addOnFailureListener {
  onError(message)  // Error handle
}
```

**Mengapa Task API lebih baik dari Thread?**
- ✅ Automatic main thread binding untuk callback
- ✅ Exception handling lebih clean
- ✅ Chainable operations (.onSuccessTask, .addOnSuccessListener)
- ✅ Backward compatibility dengan berbagai Android version

---

## 🚀 Cara Setup

### **1. Clone Repository**
```bash
git clone https://github.com/yourusername/LatihanTensorFlowLiteprediction.git
cd LatihanTensorFlowLiteprediction
```

### **2. Prepare Model File**
```
1. Pastikan model 'rice_stock.tflite' ada di folder:
   app/src/main/assets/rice_stock.tflite
   
2. Jika belum punya model:
   - Train model menggunakan TensorFlow/Keras
   - Convert ke TFLite format (.tflite)
   - Copy ke folder assets/
```

### **3. Build & Run**
```bash
# Open dengan Android Studio
# File → Open → Select folder LatihanTensorFlowLiteprediction

# Build & Run
./gradlew build
# atau tekan Run (Shift + F10) di Android Studio

# Target: Android API 24+
# Device/Emulator: Preferably physical device untuk GPU support
```

### **4. Dependencies (Already in build.gradle.kts)**
```kotlin
// TensorFlow Lite
implementation("org.tensorflow:tensorflow-lite-support:0.4.4")
implementation("org.tensorflow:tensorflow-lite:2.13.0")

// Google Play Services TfLite (Managed Runtime)
implementation("com.google.android.gms:play-services-tflite-java:16.0.1")
implementation("com.google.android.gms:play-services-tflite-gpu:16.2.0")

// AndroidX
implementation("androidx.appcompat:appcompat:1.6.1")
implementation("androidx.core:core:1.10.1")
```

---

## 📸 Screenshots

### **Home Screen - Input Sales Value**
![Screenshot Home](./screenshots/home_screen.png)
*UI untuk memasukkan nilai penjualan (sales) sebagai input prediksi*

### **Prediction Result**
![Screenshot Prediction](./screenshots/prediction_result.png)
*Hasil prediksi stok beras ditampilkan dengan format float*

### **Error Handling**
![Screenshot Error](./screenshots/error_handling.png)
*Toast message saat terjadi error (invalid input atau interpreter not loaded)*

---

## 📁 Project Structure

```
LatihanTensorFlowLiteprediction/
├── app/
│   ├── src/main/
│   │   ├── java/com/nusantara/digital/creations/
│   │   │   ├── MainActivity.kt           # Main UI Activity
│   │   │   └── PredictionHelper.kt       # TensorFlow Lite Logic
│   │   ├── res/
│   │   │   ├── layout/
│   │   │   │   └── activity_main.xml     # Main layout
│   │   │   ├── values/
│   │   │   │   └── strings.xml           # String resources
│   │   │   └── drawable/                 # App icons & drawables
│   │   └── assets/
│   │       └── rice_stock.tflite         # TensorFlow Lite Model
│   └── build.gradle.kts                  # App dependencies
├── gradle/
│   └── libs.versions.toml                # Version catalog
└── build.gradle.kts                      # Project build config
```

---

## 🔍 Cara Kerja Aplikasi

### **Sequence Diagram**
```
User Input
    ↓
[MainActivity] - Input validation
    ↓
[PredictionHelper] - Convert to FloatArray
    ↓
[TensorFlow Lite Interpreter] - Run inference
    ↓
[GPU Delegate] (jika support) atau [CPU]
    ↓
Output FloatArray
    ↓
onResult Callback
    ↓
[MainActivity] - Display di TextView
```

### **Detailed Flow**

1. **User Interface (MainActivity.kt)**
   - User input sales value di EditText
   - Klik tombol "Predict"
   - getValue() → PredictionHelper.predict(input)

2. **ML Processing (PredictionHelper.kt)**
   - Init: Load model & create interpreter (dengan GPU jika available)
   - Predict: Convert String → FloatArray → Run interpreter
   - Result: FloatArray[0][0] → Convert to String → onResult callback

3. **Result Display**
   - MainActivity menerima callback
   - Update TextView dengan hasil prediksi
   - Toast jika error

---

## ⚙️ Configuration

### **Minimum Android API Level**
```gradle
minSdk = 24  // Android 7.0 (Nougat)
compileSdk = 34 // Android 14
targetSdk = 34
```

### **GPU Support Check**
```kotlin
// Device check dilakukan otomatis di PredictionHelper.init()
// Output: isGPUSupported Boolean flag
// GPU acceleration hanya digunakan jika true
```

---

## 🐛 Troubleshooting

| Masalah | Solusi |
|---------|--------|
| **Model file not found** | Pastikan `rice_stock.tflite` di `app/src/main/assets/` |
| **TFLite not initialized** | Tunggu init selesai sebelum predict, atau implement loading indicator |
| **Invalid input error** | User harus input valid Float number (gunakan input filter di EditText) |
| **GPU not available** | Normal! Device fallback ke CPU execution (lebih lambat tapi tetap bekerja) |
| **OutOfMemory exception** | Kurangi batch size atau gunakan quantized model |

---

## 📖 Referensi & Learning Resources

### **Official Documentation**
- [TensorFlow Lite Android Guide](https://www.tensorflow.org/lite/guide/android)
- [TensorFlow Lite GPU Delegate](https://www.tensorflow.org/lite/performance/gpu)
- [Android WindowInsets API](https://developer.android.com/develop/ui/views/system-ui-behavior/insets)

### **Concepts Depth Dive**
- [Native Memory Management in Android](https://developer.android.com/topic/performance/memory-management)
- [FileChannel Memory Mapping](https://docs.oracle.com/javase/tutorial/nio/channels/mapfile.html)
- [Google Play Services Task API](https://developers.google.com/android/guides/tasks)

---

## 🎓 Learning Outcomes

Setelah mempelajari project ini, Anda akan memahami:

✅ Cara integrate TensorFlow Lite ke Android app  
✅ GPU acceleration untuk ML inference  
✅ Memory-efficient file loading dengan memory mapping  
✅ Native resource lifecycle management  
✅ Async task handling dengan callback pattern  
✅ Modern Android UI dengan edge-to-edge display  
✅ View Binding best practices  

---

## 📝 License

This project is for educational purposes. Freely use and modify for learning.

---

## 👤 Author

**Muhammad** - Android Development & ML Integration Learning  
Created: May 2026

---

## 🤝 Contributing

Contributions are welcome! Feel free to:
- Report issues
- Improve documentation
- Add more ML models
- Optimize performance

---

## 🎯 Next Steps / Advanced Topics

Setelah master project ini, coba:

1. **Model Quantization**: Kurangi model size 10x dengan quantization
2. **Batch Inference**: Predict multiple inputs sekaligus
3. **On-device Training**: Fine-tune model di device dengan TFLite
4. **Multi-model Ensemble**: Combine multiple models untuk akurasi lebih tinggi
5. **Camera Integration**: Real-time prediction dari camera input
6. **Database Caching**: Simpan prediction history di Room/SQLite

---

**⭐ If you find this project helpful, please star the repository!**

---

*Last Updated: May 12, 2026*

