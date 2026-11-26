package cz.trexify.timetracker.ui

import retrofit2.HttpException
import java.io.IOException

internal fun errorMessage(error: Exception): String = when (error) {
    is HttpException -> when (error.code()) {
        401, 403 -> "Relace vypršela nebo nemáš oprávnění. Přihlas se znovu."
        400 -> "API odmítlo požadavek. Zkontroluj údaje a aktuální stav měření."
        404 -> "Projekt nebo záznam už není dostupný."
        else -> "Chyba API (${error.code()}). Zkus akci zopakovat."
    }

    is IOException -> "Nepodařilo se připojit. Zkontroluj připojení k internetu."
    is IllegalArgumentException -> error.message ?: "Zkontroluj vyplněné údaje."
    else -> "Operace se nezdařila. Zkus ji zopakovat."
}
