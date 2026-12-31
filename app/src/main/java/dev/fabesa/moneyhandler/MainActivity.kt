package dev.fabesa.moneyhandler

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider
import dev.fabesa.moneyhandler.accounts.AccountsScreen
import dev.fabesa.moneyhandler.accounts.AccountDetailScreen
import dev.fabesa.moneyhandler.accounts.AccountsViewModel

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val language = readAppLanguage(newBase)
        val localizedConfiguration = Configuration().apply {
            setLocales(LocaleList(language.locale))
            setLayoutDirection(language.locale)
        }
        super.attachBaseContext(newBase.createConfigurationContext(localizedConfiguration))
    }

    private fun changeLanguage(language: AppLanguage) {
        if (language == readAppLanguage(this)) return
        getSharedPreferences(LANGUAGE_PREFERENCES, MODE_PRIVATE).edit()
            .putString(LANGUAGE_KEY, language.name).apply()
        recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = ViewModelProvider(this)[AccountsViewModel::class.java]
        setContent { MoneyHandlerApp(model, readAppLanguage(this), ::changeLanguage) }
    }
}

@Composable
fun MoneyHandlerApp(model: AccountsViewModel, language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF9ED9C5))
    } else {
        lightColorScheme(primary = Color(0xFF124F42))
    }
    MaterialTheme(colorScheme = colors) {
        Scaffold(modifier = Modifier.fillMaxSize()) { insets ->
            if (model.selectedAccount != null) {
                BackHandler { model.closeAccount() }
                AccountDetailScreen(model, insets)
            } else AccountsScreen(model, insets, language, onLanguageChange)
        }
    }
}
