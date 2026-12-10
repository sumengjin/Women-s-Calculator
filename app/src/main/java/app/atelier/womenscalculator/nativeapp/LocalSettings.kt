package app.atelier.womenscalculator.nativeapp

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow

private val Context.localSettingsStore by preferencesDataStore(name = "womens_calculator_settings")

@Composable
fun rememberLocalString(key: String, initialValue: String): MutableState<String> =
    rememberLocalStringWithReady(key, initialValue).first

@Composable
fun rememberLocalStringWithReady(
    key: String,
    initialValue: String
): Pair<MutableState<String>, MutableState<Boolean>> {
    val context = LocalContext.current.applicationContext
    val preferenceKey = remember(key) { stringPreferencesKey(key) }
    val state = remember(key) { mutableStateOf(initialValue) }
    val ready = remember(key) { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(context, key) {
        var userEdited = false
        val persistenceJob = launch(start = CoroutineStart.UNDISPATCHED) {
            snapshotFlow { state.value }.drop(1).collectLatest { value ->
                userEdited = true
                context.localSettingsStore.edit { preferences ->
                    preferences[preferenceKey] = value
                }
            }
        }
        val saved = context.localSettingsStore.data.first()[preferenceKey]
        if (saved != null && !userEdited) state.value = saved
        ready.value = true
        persistenceJob.join()
    }
    return state to ready
}
