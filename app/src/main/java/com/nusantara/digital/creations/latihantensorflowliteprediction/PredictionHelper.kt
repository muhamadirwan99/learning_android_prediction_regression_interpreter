package com.nusantara.digital.creations.latihantensorflowliteprediction

import android.content.Context
import android.content.res.AssetManager
import android.util.Log
import com.google.android.gms.tflite.client.TfLiteInitializationOptions
import com.google.android.gms.tflite.gpu.support.TfLiteGpu
import com.google.android.gms.tflite.java.TfLite
import org.tensorflow.lite.InterpreterApi
import org.tensorflow.lite.gpu.GpuDelegateFactory
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * [PredictionHelper] adalah utility class yang menangani semua proses related dengan TensorFlow Lite.
 *
 * Tanggung jawab utama:
 * - Inisialisasi TensorFlow Lite runtime (dengan GPU support jika tersedia)
 * - Load model dari asset folder
 * - Menjalankan prediksi dan mengembalikan hasil melalui callback
 * - Cleanup resource (close interpreter dan native memory)
 *
 * Alur inisialisasi:
 * 1. Cek apakah GPU delegate tersedia di device (via [TfLiteGpu.isGpuDelegateAvailable])
 * 2. Inisialisasi TfLite runtime dengan opsi GPU jika tersedia
 * 3. Load model .tflite dari asset folder
 * 4. Buat interpreter dengan optional GPU delegate untuk acceleration
 *
 * ⚠️ NOTE: Pastikan model file (rice_stock.tflite) ada di folder `assets/` di project, jika tidak akan throw IOException
 */
class PredictionHelper(
    private val modelName: String = "rice_stock.tflite", // Nama file model di asset folder
    val context: Context,
    private val onResult: (String) -> Unit, // Callback saat prediksi berhasil
    private val onError: (String) -> Unit, // Callback saat terjadi error
) {
    private var interpreter: InterpreterApi? = null // Instance interpreter TensorFlow Lite
    private var isGPUSupported: Boolean = false // Flag untuk track apakah device support GPU

    init {
        /**
         * Task asyn untuk mengecek GPU availability dan menginisialisasi TfLite runtime.
         *
         * Alasan menggunakan async task:
         * - Inisialisasi TfLite adalah operasi blocking dan perlu callback handling
         * - Menggunakan Task API dari Google Play Services untuk maintain compatibility dengan berbagai Android version
         * - Jika langsung call synchronous di main thread, bisa cause ANR (Application Not Responding)
         */
        TfLiteGpu.isGpuDelegateAvailable(context).onSuccessTask { gpuAvailable ->
            // Jika GPU tersedia, aktifkan GPU delegate untuk acceleration
            val optionsBuilder = TfLiteInitializationOptions.builder()
            if (gpuAvailable) {
                optionsBuilder.setEnableGpuDelegateSupport(true)
                isGPUSupported = true // Set flag agar nanti bisa digunakan saat membuat interpreter
            }
            TfLite.initialize(context, optionsBuilder.build())
        }.addOnSuccessListener {
            // Setelah TfLite berhasil diinisialisasi, load model dari asset
            loadLocalModel()
        }.addOnFailureListener {
            // Jika inisialisasi TfLite gagal, invoke error callback
            onError(context.getString(R.string.tflite_is_not_initialized_yet))
        }
    }

    /**
     * [loadLocalModel] membaca file model .tflite dari asset folder dan mempersiapkannya
     * untuk digunakan oleh interpreter.
     *
     * Alasan menggunakan MappedByteBuffer:
     * - **Memory efficient**: Menggunakan memory-mapped file yang tidak load seluruh file ke heap
     * - **Direct access**: TensorFlow Lite interpreter memerlukan direct buffer access
     * - **Recommended**: Google officially merekomendasikan MappedByteBuffer untuk TfLite models
     *
     * Proses:
     * 1. Baca file model dari asset folder
     * 2. Konversi ke MappedByteBuffer
     * 3. Pass ke interpreter initialization
     */
    private fun loadLocalModel() {
        try {
            val buffer: ByteBuffer = loadModelFile(context.assets, modelName)
            initializeInterpreter(buffer)
        } catch (ioException: IOException) {
            // Jika gagal baca file, log error dan callback error ke UI
            ioException.printStackTrace()
        }
    }

    /**
     * [initializeInterpreter] membuat instance baru dari TensorFlow Lite interpreter.
     *
     * Alasan melakukan close() dulu:
     * - **Resource cleanup**: Jika sudah ada interpreter lama, harus ditutup sebelum membuat yang baru
     * - **Prevent memory leak**: Native resources dari interpreter lama harus dibebaskan
     * - **Safe reinit**: Memastikan hanya ada satu active interpreter
     *
     * Opsi yang dikonfigurasi:
     * - **FROM_SYSTEM_ONLY**: Gunakan TensorFlow Lite runtime dari sistem (bukan bundled version)
     * - **GpuDelegateFactory**: Tambahkan GPU delegate jika device support GPU untuk acceleration
     *   - GPU acceleration bisa membuat inference jauh lebih cepat pada device dengan GPU bagus
     *
     * ⚠️ NOTE: Jika device tidak support operasi tertentu, GPU delegate fallback ke CPU execution
     */
    private fun initializeInterpreter(model: Any) {
        interpreter?.close() // Close interpreter lama jika ada

        try {
            val options = InterpreterApi.Options()
                .setRuntime(InterpreterApi.Options.TfLiteRuntime.FROM_SYSTEM_ONLY)
            if (isGPUSupported) {
                // Hanya tambahkan GPU delegate jika GPU tersedia di device
                options.addDelegateFactory(GpuDelegateFactory())
            }
            if (model is ByteBuffer) {
                // Create interpreter dengan model ByteBuffer dan options yang sudah dikonfigurasi
                interpreter = InterpreterApi.create(model, options)
            }
        } catch (e: Exception) {
            // Jika creation interpreter gagal, invoke error callback
            onError(e.message.toString())
            Log.e(TAG, e.message.toString())
        }
    }

    /**
     * [predict] menjalankan inference (prediction) menggunakan model TensorFlow Lite.
     *
     * Proses:
     * 1. Konversi input String menjadi FloatArray (format yang diperlukan model)
     * 2. Siapkan output array untuk menampung hasil prediksi dari model
     * 3. Run interpreter dengan input array dan output array
     * 4. Hasil akan tersimpan di outputArray yang bisa diakses setelah execution
     *
     * Format data:
     * - **input**: Float value mewakili penjualan (sales) dalam format yang model expect
     * - **output**: Array 1D dengan 1 elemen yang berisi prediksi stock dari model
     *
     * ⚠️ NOTE: Input harus valid Float value, jika user input invalid string maka akan throw NumberFormatException
     * ⚠️ NOTE: Struktur array (inputArray[0] dan outputArray[0][0]) harus sesuai dengan model signature
     *
     * Hasil:
     * - Jika berhasil, invoke onResult callback dengan string hasil prediksi
     * - Jika gagal (interpreter null atau input invalid), invoke onError callback
     */
    fun predict(inputString: String) {
        val inputArray = FloatArray(1) // Array berisi 1 input value (sales)
        inputArray[0] = inputString.toFloat() // Convert string ke float
        val outputArray = Array(1) { FloatArray(1) } // Array untuk menampung 1 output value (stock prediction)
        try {
            interpreter?.run(inputArray, outputArray) // Run model inference
            onResult(outputArray[0][0].toString()) // Return hasil prediksi ke callback
        } catch (e: Exception) {
            onError(context.getString(R.string.no_tflite_interpreter_loaded)) // Interpreter null atau invalid input
            Log.e(TAG, e.message.toString())
        }
    }

    /**
     * [loadModelFile] membaca file model dari asset folder dan mengkonversinya ke MappedByteBuffer.
     *
     * Teknik memory mapping:
     * - **FileChannel.map()**: Memetakan file ke virtual memory space tanpa load seluruh file ke heap
     * - **READ_ONLY mode**: Model file hanya dibaca, tidak ditulis, jadi menggunakan read-only mapping
     * - **startOffset & declaredLength**: Memastikan hanya bagian file yang relevan yang dipetakan
     *
     * Alasan menggunakan try-with-resources:
     * - **Auto cleanup**: Secara otomatis menutup FileDescriptor dan FileInputStream setelah selesai
     * - **Exception safe**: Bahkan jika terjadi exception, resource tetap akan ditutup
     * - **Best practice**: Mencegah resource leak pada file descriptor dan stream
     *
     * Return value (MappedByteBuffer):
     * - Hasil mapping yang bisa langsung digunakan oleh TensorFlow Lite interpreter
     * - Memory-efficient karena tidak load seluruh file ke heap
     */
    private fun loadModelFile(assetManager: AssetManager, modelPath: String): MappedByteBuffer {
        assetManager.openFd(modelPath).use { fileDescriptor ->
            FileInputStream(fileDescriptor.fileDescriptor).use { inputStream ->
                val fileChannel = inputStream.channel
                val startOffset = fileDescriptor.startOffset
                val declaredLength = fileDescriptor.declaredLength
                // Map file ke memory sebagai read-only buffer
                return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
            }
        }
    }

    /**
     * [close] menutup interpreter dan membebaskan semua native resources.
     *
     * Penting untuk dipanggil pada:
     * - Activity onDestroy() untuk cleanup database interpreter
     * - Saat tidak lagi membutuhkan prediksi
     * - Sebelum membuat interpreter baru
     *
     * Alasan critical:
     * - **Native memory**: Interpreter menggunakan C++ native code yang allocate native memory
     * - **Not auto-cleanup**: Java GC tidak bisa cleanup native memory secara otomatis
     * - **Prevent memory leak**: Tanpa close(), native memory akan terus tertanam dan nunggak
     * - **Device resource**: GPU memory (jika pakai GPU delegate) juga perlu dibebaskan
     */
    fun close() {
        interpreter?.close()
    }

    /**
     * [companion object] menyimpan constant yang digunakan untuk logging.
     * TAG digunakan di logcat saat debug untuk memudahkan filtering log message
     */
    companion object {
        private const val TAG = "PredictionHelper"
    }

}