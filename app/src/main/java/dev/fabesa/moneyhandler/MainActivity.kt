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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider
import dev.fabesa.moneyhandler.accounts.AccountsScreen
import dev.fabesa.moneyhandler.accounts.AccountDetailScreen
import dev.fabesa.moneyhandler.accounts.AccountsViewModel

class MainActivity : ComponentActivity() {
    private lateinit var model: AccountsViewModel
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
        model = ViewModelProvider(this)[AccountsViewModel::class.java]
        setContent { MoneyHandlerApp(model, readAppLanguage(this), ::changeLanguage) }
    }

    override fun onResume() {
        super.onResume()
        if (::model.isInitialized) model.refreshDate()
    }
}

@Composable
fun MoneyHandlerApp(model: AccountsViewModel, language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit) {
    LaunchedEffect(model) {
        while (true) {
            delay(60_000L)
            model.refreshDate()
        }
    }
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF9ED9C5))
    } else {
        lightColorScheme(primary = Color(0xFF124F42))
    }
    MaterialTheme(colorScheme = colors) {
        Scaffold(modifier = Modifier.fillMaxSize(), topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(stringResource(R.string.home_title),
                    Modifier.weight(1f).testTag("home_title"),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                AppLanguage.entries.forEach { option ->
                    val label = stringResource(if (option == AppLanguage.ES)
                        R.string.language_spanish else R.string.language_english)
                    FilterChip(
                        selected = language == option,
                        onClick = { onLanguageChange(option) },
                        enabled = !model.saving && !model.movementSaving && !model.budgetSaving && model.budgetMonth == null && model.pendingDeletion == null,
                        label = { Text(option.name, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("language_${option.name}").semantics { contentDescription = label }
                    )
                }
            }
        }) { insets ->
            if (model.selectedAccount != null) {
                BackHandler { model.closeAccount() }
                AccountDetailScreen(model, insets)
            } else AccountsScreen(model, insets)
        }
    }
}
