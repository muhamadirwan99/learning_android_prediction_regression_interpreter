package com.nusantara.digital.creations.latihantensorflowliteprediction

import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.nusantara.digital.creations.latihantensorflowliteprediction.databinding.ActivityMainBinding

/**
 * [MainActivity] adalah Activity utama aplikasi yang bertanggung jawab untuk:
 * - Mengelola interaksi antara UI (input dari user) dengan logika prediksi
 * - Menampilkan hasil prediksi dari TensorFlow Lite model
 *
 * Alur kerja:
 * 1. User memasukkan nilai penjualan di EditText
 * 2. Klik tombol "Predict"
 * 3. Input dikirim ke [PredictionHelper] untuk diproses
 * 4. Hasil ditampilkan di TextView atau error ditampilkan dalam Toast
 */
class MainActivity : AppCompatActivity() {
    /**
     * [binding] menggunakan View Binding untuk akses view yang type-safe
     * dan memory-efficient dibanding findViewById()
     */
    private lateinit var binding: ActivityMainBinding

    /**
     * [predictionHelper] menangani pemrosesan model TensorFlow Lite.
     * Digunakan untuk menjalankan prediksi dan mengelola resource interpreter
     */
    private lateinit var predictionHelper: PredictionHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // enableEdgeToEdge() memungkinkan UI untuk meluas ke edge of screen (edge-to-edge display)
        // Ini penting untuk memanfaatkan seluruh ruang layar di device modern
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        /**
         * ViewCompat.setOnApplyWindowInsetsListener() diperlukan untuk:
         * - Mendeteksi insets yang disebabkan oleh system UI (status/navigation bar)
         * - Mengatur padding secara otomatis agar konten tidak tertutup oleh system UI
         * - Implementasi ini wajib saat menggunakan enableEdgeToEdge()
         *
         * ⚠️ NOTE: Jika tidak diatur, konten akan tertutup oleh status bar atau navigation bar
         */
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        /**
         * Inisialisasi [PredictionHelper] dengan callback untuk menangani hasil atau error:
         * - onResult: Callback yang dipicu saat prediksi berhasil, untuk menampilkan hasil
         * - onError: Callback yang dipicu saat terjadi error, untuk menampilkan pesan error
         */
        predictionHelper = PredictionHelper(
            context = this,
            onResult = { result ->
                // Hasil prediksi ditampilkan di TextView untuk user
                binding.tvResult.text = result
            },
            onError = { errorMessage ->
                // Error ditampilkan dalam Toast agar user segera tahu ada masalah
                Toast.makeText(this@MainActivity, errorMessage, Toast.LENGTH_SHORT).show()
            }
        )

        /**
         * Click listener pada tombol "Predict" untuk memicu prediksi:
         * 1. Ambil input dari EditText
         * 2. Pass ke predictionHelper.predict() untuk diproses oleh model TensorFlow Lite
         * 3. Hasil atau error akan ditangani oleh callback yang sudah didefinisikan
         */
        binding.btnPredict.setOnClickListener {
            val input = binding.edSales.text.toString()
            predictionHelper.predict(input)
        }
    }

    /**
     * onDestroy() dipanggil saat Activity akan dihancurkan (ditekan tombol back atau system menghapus).
     *
     * Alasan diperlukan:
     * - **Memory cleanup**: Menutup interpreter TensorFlow Lite untuk membebaskan native resources
     * - **Prevent memory leak**: Interpreter menggunakan native memory (C++) yang tidak secara otomatis
     *   dikelola oleh Java GC, jadi perlu ditutup secara eksplisit
     * - **Best practice**: Cleanup resource dalam lifecycle method yang sesuai
     */
    override fun onDestroy() {
        super.onDestroy()
        predictionHelper.close() // Tutup interpreter dan bebaskan resource native
    }
}