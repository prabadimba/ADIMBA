package com.example

import android.app.Application
import com.example.data.local.AdimbaDatabase
import com.example.data.repository.PosRepository

class AdimbaApplication : Application() {
    val database: AdimbaDatabase by lazy { AdimbaDatabase.getInstance(this) }
    val repository: PosRepository by lazy { PosRepository(database) }
}
