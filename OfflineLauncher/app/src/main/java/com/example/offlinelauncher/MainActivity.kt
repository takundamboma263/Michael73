package com.example.offlinelauncher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.offlinelauncher.databinding.ActivityMainBinding
import java.util.Locale

class MainActivity : AppCompatActivity() {
	private lateinit var binding: ActivityMainBinding
	private var speechRecognizer: SpeechRecognizer? = null

	private val requestAudioPermission =
		registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
			if (granted) {
				startListening()
			} else {
				Toast.makeText(this, "Microphone permission is required for voice commands.", Toast.LENGTH_SHORT).show()
			}
		}

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		binding = ActivityMainBinding.inflate(layoutInflater)
		setContentView(binding.root)

		setupButtons()
		ensureBatteryOptimizationExemption()
	}

	private fun setupButtons() {
		binding.buttonPhone.setOnClickListener { openDialer() }
		binding.buttonWhatsapp.setOnClickListener { openAppByPackage("com.whatsapp", "WhatsApp") }
		binding.buttonCamera.setOnClickListener { openCamera() }
		binding.buttonYoutube.setOnClickListener { openAppByPackage("com.google.android.youtube", "YouTube") }
		binding.buttonContacts.setOnClickListener { openContacts() }
		binding.buttonTiktok.setOnClickListener {
			// Try common TikTok package names
			if (!openAppByPackage("com.zhiliaoapp.musically", "TikTok")) {
				openAppByPackage("com.ss.android.ugc.trill", "TikTok")
			}
		}
		binding.buttonMic.setOnClickListener { ensureAudioPermissionAndListen() }
	}

	private fun ensureAudioPermissionAndListen() {
		if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
			== PackageManager.PERMISSION_GRANTED) {
			startListening()
		} else {
			requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
		}
	}

	private fun startListening() {
		if (!SpeechRecognizer.isRecognitionAvailable(this)) {
			Toast.makeText(this, "Speech recognition is not available on this device.", Toast.LENGTH_SHORT).show()
			return
		}

		if (speechRecognizer == null) {
			speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
			speechRecognizer?.setRecognitionListener(object : RecognitionListener {
				override fun onReadyForSpeech(params: Bundle?) {}
				override fun onBeginningOfSpeech() {}
				override fun onRmsChanged(rmsdB: Float) {}
				override fun onBufferReceived(buffer: ByteArray?) {}
				override fun onEndOfSpeech() {}
				override fun onError(error: Int) {
					Toast.makeText(this@MainActivity, "Speech error: $error", Toast.LENGTH_SHORT).show()
				}
				override fun onResults(results: Bundle) {
					val heard = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
					val text = heard?.firstOrNull()?.lowercase(Locale.getDefault()) ?: return
					handleVoiceCommand(text)
				}
				override fun onPartialResults(partialResults: Bundle?) {}
				override fun onEvent(eventType: Int, params: Bundle?) {}
			})
		}

		val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
			putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
			putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
			putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
			putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
			putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
		}
		try {
			speechRecognizer?.startListening(intent)
		} catch (e: Exception) {
			Toast.makeText(this, "Unable to start listening.", Toast.LENGTH_SHORT).show()
		}
	}

	private fun handleVoiceCommand(text: String) {
		when {
			text.contains("call") || text.contains("phone") -> openDialer()
			text.contains("whatsapp") -> openAppByPackage("com.whatsapp", "WhatsApp")
			text.contains("camera") -> openCamera()
			text.contains("youtube") -> openAppByPackage("com.google.android.youtube", "YouTube")
			text.contains("contact") || text.contains("contacts") -> openContacts()
			text.contains("tiktok") || text.contains("tik tok") -> {
				if (!openAppByPackage("com.zhiliaoapp.musically", "TikTok")) {
					openAppByPackage("com.ss.android.ugc.trill", "TikTok")
				}
			}
			else -> Toast.makeText(this, "Command not recognized.", Toast.LENGTH_SHORT).show()
		}
	}

	private fun openDialer() {
		val dialIntent = Intent(Intent.ACTION_DIAL)
		tryStart(dialIntent, fallbackLabel = "Phone")
	}

	private fun openContacts() {
		val intent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
		tryStart(intent, fallbackLabel = "Contacts")
	}

	private fun openCamera() {
		val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
		tryStart(intent, fallbackLabel = "Camera")
	}

	private fun openAppByPackage(packageName: String, humanName: String): Boolean {
		return try {
			val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
			if (launchIntent != null) {
				launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
				startActivity(launchIntent)
				true
			} else {
				Toast.makeText(this, "$humanName not installed.", Toast.LENGTH_SHORT).show()
				false
			}
		} catch (e: Exception) {
			Toast.makeText(this, "Unable to open $humanName.", Toast.LENGTH_SHORT).show()
			false
		}
	}

	private fun tryStart(intent: Intent, fallbackLabel: String) {
		intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		try {
			startActivity(intent)
		} catch (e: ActivityNotFoundException) {
			Toast.makeText(this, "No app can handle $fallbackLabel.", Toast.LENGTH_SHORT).show()
		}
	}

	private fun ensureBatteryOptimizationExemption() {
		try {
			val pm = getSystemService(PowerManager::class.java)
			if (pm != null && !pm.isIgnoringBatteryOptimizations(packageName)) {
				val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
					data = Uri.parse("package:" + packageName)
				}
				startActivity(intent)
			}
		} catch (_: Exception) {}
	}

	override fun onDestroy() {
		speechRecognizer?.destroy()
		speechRecognizer = null
		super.onDestroy()
	}
}