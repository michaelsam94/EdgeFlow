package com.michael.edgeflow

import android.app.Application
import com.michael.edgeflow.data.EdgeFlowRepository

class EdgeFlowApplication : Application() {

    lateinit var repository: EdgeFlowRepository
        private set

    override fun onCreate() {
        super.onCreate()
        INSTANCE = this
        repository = EdgeFlowRepository(this)
    }

    companion object {
        private var INSTANCE: EdgeFlowApplication? = null

        fun getRepository(): EdgeFlowRepository {
            return INSTANCE?.repository ?: throw IllegalStateException("Application class not initialized yet!")
        }
    }
}
