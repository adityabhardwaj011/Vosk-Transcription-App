package com.example.vosktranscriptionapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.vosktranscriptionapp.databinding.ActivityMainBinding
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.android.RecognitionListener
import org.vosk.Recognizer
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.io.IOException

class MainActivity : AppCompatActivity(), RecognitionListener {

    private lateinit var binding: ActivityMainBinding

    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var isListening = false

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                initializeModel()
            } else {
                updateStatus("Permission to record audio denied.")
                binding.recognizeButton.isEnabled = false
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        LibVosk.setLogLevel(LogLevel.INFO)

        binding.recognizeButton.setOnClickListener {
            toggleRecognition()
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            initializeModel()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun initializeModel() {
        updateStatus("Initializing model...")
        binding.recognizeButton.isEnabled = false

        // The unpack method is asynchronous and uses callbacks.
        StorageService.unpack(this, "model-en-us", "model",
            { model ->
                this.model = model
                updateStatus("Model loaded. Ready to listen.")
                binding.recognizeButton.isEnabled = true
            },
            { exception ->
                updateStatus("Failed to unpack model: ${exception.message}")
            })
    }

    private fun toggleRecognition() {
        if (isListening) {
            stopRecognition()
        } else {
            startRecognition()
        }
    }

    private fun startRecognition() {
        val currentModel = model
        if (currentModel!= null) {
            try {
                val rec = Recognizer(currentModel, 16000.0f)
                speechService = SpeechService(rec, 16000.0f)
                speechService?.startListening(this)
                isListening = true
                binding.recognizeButton.text = getString(R.string.stop_listening)
                updateStatus("Listening...")
            } catch (e: IOException) {
                updateStatus("Error starting recognition: ${e.message}")
            }
        } else {
            updateStatus("Model not initialized.")
        }
    }

    private fun stopRecognition() {
        speechService?.stop()
        speechService = null
        isListening = false
        binding.recognizeButton.text = getString(R.string.start_listening)
        updateStatus("Stopped.")
    }

    override fun onDestroy() {
        super.onDestroy()
        speechService?.stop()
        speechService?.shutdown()
    }

    // Replace your old updateStatus function with this one
    private fun updateStatus(status: String) {
        runOnUiThread {
            binding.statusText.text = status // <-- This is the important change
        }
    }

    override fun onResult(hypothesis: String) {
        val jsonObject = JSONObject(hypothesis)
        val text = jsonObject.getString("text")
        runOnUiThread {
            binding.resultText.append("\n" + text)
        }
    }

    // Replace your old onPartialResult function with this one
    override fun onPartialResult(hypothesis: String) {
        val jsonObject = JSONObject(hypothesis)
        val partialText = jsonObject.getString("partial")
        // Update the status view with the partial result
        updateStatus("Listening... $partialText")
    }

    override fun onFinalResult(hypothesis: String) {
        val jsonObject = JSONObject(hypothesis)
        val text = jsonObject.getString("text")
        runOnUiThread {
            // Check if the final text is not empty before appending
            if (text.isNotBlank()) {
                binding.resultText.append("\n" + text)
            }
        }
    }

    override fun onError(e: Exception) {
        updateStatus("Error: ${e.message}")
    }

    override fun onTimeout() {
        updateStatus("Timeout. Please try again.")
        stopRecognition()
    }
}