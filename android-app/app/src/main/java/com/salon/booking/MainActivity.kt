package com.salon.booking

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    companion object {
        private const val REQ_PERMISSIONS = 1001
    }

    private lateinit var tvPermStatus: TextView
    private lateinit var etApiUrl: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<TextView>(R.id.tvBrandName).text = BrandConfig.SALON_NAME
        findViewById<TextView>(R.id.tvBrandTagline).text = BrandConfig.SALON_TAGLINE

        tvPermStatus = findViewById(R.id.tvPermStatus)
        etApiUrl = findViewById(R.id.etApiUrl)
        etApiUrl.setText(BrandConfig.getApiUrl(this))

        findViewById<Button>(R.id.btnGrantOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Overlay permission already enabled!", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnGrantPhone).setOnClickListener {
            val perms = mutableListOf(
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            ActivityCompat.requestPermissions(this, perms.toTypedArray(), REQ_PERMISSIONS)
        }

        findViewById<Button>(R.id.btnSaveUrl).setOnClickListener {
            val url = etApiUrl.text.toString().trim()
            BrandConfig.setApiUrl(this, url)
            Toast.makeText(this, "API URL Saved!", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnTestPopup).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Please enable 'Pop-Up Over Apps' first!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val intent = Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_SHOW
                putExtra(OverlayService.EXTRA_PHONE, BrandConfig.DEMO_TEST_PHONE)
                putExtra(OverlayService.EXTRA_IS_DEMO, true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
    }

    private fun updatePermissionStatus() {
        val overlayOk = Settings.canDrawOverlays(this)
        val phoneOk = ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        tvPermStatus.text = "Pop-up Over Apps: ${if (overlayOk) "READY" else "PENDING"}\n" +
            "Call Detection: ${if (phoneOk) "READY" else "PENDING"}"
    }
}
