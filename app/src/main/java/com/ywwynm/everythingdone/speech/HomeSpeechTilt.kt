package com.ywwynm.everythingdone.speech

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolTuning
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolHomeTiltSession
import com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost

/** 首页可见时才订阅倾斜，预热不占用传感器；坐标与录音弹窗一致。 */
internal class HomeSpeechTilt(private val activity: Activity) {
    private val lock = Any()
    private var registration: Registration? = null
    private var originalOrientation: Int? = null

    private inner class Registration(
        val manager: SensorManager, val thread: HandlerThread,
        val pose: FableSolHomeTiltSession, val rotation: Int
    ) : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) = synchronized(lock) {
            if (registration !== this || event.values.size < 3) return@synchronized
            val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
            if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return@synchronized
            when (rotation) {
                Surface.ROTATION_90 -> pose.offer(y, x, z)
                Surface.ROTATION_180 -> pose.offer(x, -y, z)
                Surface.ROTATION_270 -> pose.offer(-y, -x, z)
                else -> pose.offer(-x, y, z)
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun start(water: WaveVisualizerFableSolHost) {
        stop()
        water.setContainerGravity(0f, 1f, 0f)
        if (!FableSolTuning.liveTiltEnabled(activity)) return
        val manager = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val thread = HandlerThread("HomeSpeechTilt").also { it.start() }
        val next = Registration(manager, thread, water.beginHomeTilt(), activity.windowManager.defaultDisplay.rotation)
        synchronized(lock) { registration = next }
        if (!manager.registerListener(next, sensor, SensorManager.SENSOR_DELAY_GAME, Handler(thread.looper))) {
            stop(); return
        }
        originalOrientation = activity.requestedOrientation
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
    }

    fun onEntranceStarted() = synchronized(lock) { registration?.pose?.startPresentation() }

    /** 退场期间停收样本但保持方向；窗口完成退出后恢复原方向，避免途中重排。 */
    fun stop(restoreOrientation: Boolean = true) {
        val previous = synchronized(lock) { registration.also { registration = null } }
        previous?.let { it.pose.close(); it.manager.unregisterListener(it); it.thread.quitSafely() }
        if (restoreOrientation) originalOrientation?.let {
            originalOrientation = null
            activity.requestedOrientation = it
        }
    }
}
