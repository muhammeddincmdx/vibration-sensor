package com.mdstudio.vibrationsensorapp

import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.mdstudio.vibrationsensorapp.databinding.ActivitySettingsBinding
import java.text.NumberFormat

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var settingsManager: SettingsManager
    private val formatter by lazy {
        NumberFormat.getNumberInstance(resources.configuration.locales[0]).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setApplicationLocales(SettingsManager(this).applicationLocales())
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settingsManager = SettingsManager(this)
        applyInsets()

        binding.backButton.setOnClickListener { finish() }
        binding.calibrationSwitch.isChecked = settingsManager.calibrationEnabled
        binding.calibrationSwitch.setOnCheckedChangeListener { _, isChecked ->
            settingsManager.calibrationEnabled = isChecked
            updateTexts()
        }
        setupLanguageSelector()

        updateTexts()
    }

    private fun updateTexts() {
        val enabled = settingsManager.calibrationEnabled
        binding.calibrationSummary.text = if (enabled) {
            getString(R.string.settings_calibration_enabled_summary)
        } else {
            getString(R.string.settings_calibration_disabled_summary)
        }
        binding.baselineValue.text = getString(
            R.string.settings_baseline_format,
            formatter.format(settingsManager.baselineMagnitude)
        )
    }

    private fun setupLanguageSelector() {
        val options = listOf(
            LanguageOption(SettingsManager.LANGUAGE_SYSTEM, getString(R.string.language_system)),
            LanguageOption(SettingsManager.LANGUAGE_TR, getString(R.string.language_turkish)),
            LanguageOption(SettingsManager.LANGUAGE_EN, getString(R.string.language_english))
        )

        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, options.map { it.label })
        val input = binding.languageDropdown as MaterialAutoCompleteTextView
        input.setAdapter(adapter)
        input.setText(
            options.firstOrNull { it.code == settingsManager.languageOption }?.label ?: options.first().label,
            false
        )
        input.setOnItemClickListener { _, _, position, _ ->
            val selected = options[position]
            if (selected.code == settingsManager.languageOption) return@setOnItemClickListener
            settingsManager.languageOption = selected.code
            AppCompatDelegate.setApplicationLocales(settingsManager.applicationLocales())
        }
    }

    private fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.topBar.setPadding(
                binding.topBar.paddingLeft,
                systemBars.top + dpToPx(12),
                binding.topBar.paddingRight,
                binding.topBar.paddingBottom
            )
            insets
        }
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()
}

private data class LanguageOption(
    val code: String,
    val label: String
)
