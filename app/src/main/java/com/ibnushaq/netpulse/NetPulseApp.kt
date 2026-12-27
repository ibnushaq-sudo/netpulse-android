package com.ibnushaq.netpulse

import android.app.Application
import com.ibnushaq.netpulse.data.LocalTrafficStore
import com.ibnushaq.netpulse.data.NetworkStatsRepository
import com.ibnushaq.netpulse.data.TrafficDatabase
import com.ibnushaq.netpulse.data.TrafficMonitor

class NetPulseApp : Application() {
    lateinit var localStore: LocalTrafficStore
        private set
    lateinit var trafficDatabase: TrafficDatabase
        private set
    lateinit var trafficMonitor: TrafficMonitor
        private set
    lateinit var statsRepository: NetworkStatsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        localStore = LocalTrafficStore(this)
        trafficDatabase = TrafficDatabase(this)
        trafficMonitor = TrafficMonitor(this, localStore, trafficDatabase)
        statsRepository = NetworkStatsRepository(trafficDatabase, localStore)
    }
}
