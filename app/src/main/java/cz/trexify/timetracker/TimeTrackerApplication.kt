package cz.trexify.timetracker

import android.app.Application

class TimeTrackerApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
