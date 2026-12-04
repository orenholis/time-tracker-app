package cz.trexify.timetracker.data

import androidx.annotation.StringRes

class ValidationException(@StringRes val messageId: Int) : IllegalArgumentException()
