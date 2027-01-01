package com.ggspace.free

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AppItem(val name: String, val pkg: String, val game: Boolean)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    val state = repo.state.stateIn(viewModelScope, SharingStarted.Eagerly, State())
    val apps = MutableStateFlow<List<AppItem>>(emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = app.packageManager
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            apps.value = pm.queryIntentActivities(main, 0).map {
                val info = it.activityInfo.applicationInfo
                AppItem(it.loadLabel(pm).toString(), info.packageName, info.category == ApplicationInfo.CATEGORY_GAME)
            }.filter { it.pkg != app.packageName }.distinctBy { it.pkg }.sortedBy { it.name.lowercase() }
        }
    }

    fun update(f: (State) -> State) { viewModelScope.launch { repo.update(f) } }
}
