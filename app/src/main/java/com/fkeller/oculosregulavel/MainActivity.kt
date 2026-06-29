package com.fkeller.oculosregulavel

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var root: FrameLayout
    private lateinit var previewView: PreviewView
    private lateinit var frozenView: ImageView
    private lateinit var statusText: TextView
    private lateinit var zoomSlider: SeekBar
    private lateinit var exposureSlider: SeekBar
    private lateinit var freezeButton: Button

    private var camera: Camera? = null
    private var frozenBitmap: Bitmap? = null
    private var isFrozen = false
    private var suppressZoomCallback = false
    private var suppressExposureCallback = false

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            buildCameraUi()
            startCamera()
        } else {
            showPermissionUi()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemUi()

        if (hasCameraPermission()) {
            buildCameraUi()
            startCamera()
        } else {
            showPermissionUi()
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        frozenBitmap?.recycle()
        camera = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildCameraUi() {
        root = FrameLayout(this).also {
            it.setBackgroundColor(Color.BLACK)
            setContentView(it)
        }

        previewView = PreviewView(this).also {
            it.scaleType = PreviewView.ScaleType.FILL_CENTER
            root.addView(it, FrameLayout.LayoutParams(matchParent(), matchParent()))
            it.setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_UP && !isFrozen) {
                    view.performClick()
                    focusAt(event.x, event.y)
                }
                true
            }
        }

        frozenView = ImageView(this).also {
            it.scaleType = ImageView.ScaleType.FIT_CENTER
            it.setBackgroundColor(Color.BLACK)
            it.visibility = View.GONE
            root.addView(it, FrameLayout.LayoutParams(matchParent(), matchParent()))
        }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(14))
            setBackgroundColor(Color.argb(210, 5, 7, 10))
        }
        root.addView(
            controls,
            FrameLayout.LayoutParams(matchParent(), wrapContent(), Gravity.BOTTOM)
        )

        statusText = TextView(this).apply {
            text = "Abrindo camera..."
            setTextColor(Color.WHITE)
            textSize = 15f
        }
        controls.addView(statusText, LinearLayout.LayoutParams(matchParent(), wrapContent()))

        controls.addView(label("Zoom"))
        val zoomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        controls.addView(zoomRow, LinearLayout.LayoutParams(matchParent(), wrapContent()))

        zoomRow.addView(button("-") { adjustZoom(-ZOOM_STEP) }, squareButtonParams())
        zoomSlider = SeekBar(this).apply {
            max = 100
            progress = 0
            setOnSeekBarChangeListener(simpleSeekListener { progress ->
                if (!suppressZoomCallback) {
                    setZoom(progress / 100f)
                }
            })
        }
        zoomRow.addView(zoomSlider, LinearLayout.LayoutParams(0, wrapContent(), 1f))
        zoomRow.addView(button("+") { adjustZoom(ZOOM_STEP) }, squareButtonParams())

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        controls.addView(actionRow, LinearLayout.LayoutParams(matchParent(), wrapContent()).withTopMargin(dp(8)))

        actionRow.addView(button("Longe") { applyDistancePreset() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        actionRow.addView(button("Foco") { focusCenter() }, LinearLayout.LayoutParams(0, dp(48), 1f).withStartMargin(dp(8)))

        freezeButton = button("Congelar") { toggleFreeze() }
        actionRow.addView(freezeButton, LinearLayout.LayoutParams(0, dp(48), 1f).withStartMargin(dp(8)))

        controls.addView(label("Exposicao"))
        exposureSlider = SeekBar(this).apply {
            isEnabled = false
            setOnSeekBarChangeListener(simpleSeekListener { progress ->
                if (!suppressExposureCallback) {
                    setExposureFromProgress(progress)
                }
            })
        }
        controls.addView(exposureSlider, LinearLayout.LayoutParams(matchParent(), wrapContent()))
    }

    private fun showPermissionUi() {
        root = FrameLayout(this).also {
            it.setBackgroundColor(Color.rgb(5, 7, 10))
            setContentView(it)
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        root.addView(panel, FrameLayout.LayoutParams(matchParent(), matchParent()))

        panel.addView(TextView(this).apply {
            text = "Permita o acesso a camera para usar a lente digital."
            setTextColor(Color.WHITE)
            textSize = 20f
            gravity = Gravity.CENTER
        })
        panel.addView(button("Permitir camera") {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }, LinearLayout.LayoutParams(matchParent(), dp(54)).withTopMargin(dp(20)))
    }

    private fun showCameraError(error: Throwable) {
        root = FrameLayout(this).also {
            it.setBackgroundColor(Color.rgb(5, 7, 10))
            setContentView(it)
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        root.addView(panel, FrameLayout.LayoutParams(matchParent(), matchParent()))

        panel.addView(TextView(this).apply {
            text = "Nao foi possivel abrir a camera."
            setTextColor(Color.WHITE)
            textSize = 21f
            gravity = Gravity.CENTER
        })
        panel.addView(TextView(this).apply {
            text = error.message?.takeIf { it.isNotBlank() } ?: error::class.java.simpleName
            setTextColor(Color.rgb(205, 231, 255))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        })
        panel.addView(button("Tentar novamente") {
            buildCameraUi()
            startCamera()
        }, LinearLayout.LayoutParams(matchParent(), dp(54)).withTopMargin(dp(20)))
    }

    private fun startCamera() {
        try {
            val providerFuture = ProcessCameraProvider.getInstance(this)
            providerFuture.addListener({
                try {
                    val cameraProvider = providerFuture.get()
                    val cameraSelector = selectCamera(cameraProvider)
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    cameraProvider.unbindAll()
                    camera = cameraProvider.bindToLifecycle(this, cameraSelector, preview)
                    configureCameraControls()
                    statusText.text = "Ajuste zoom, foco e exposicao conforme a necessidade"
                } catch (error: Throwable) {
                    showCameraError(error)
                }
            }, ContextCompat.getMainExecutor(this))
        } catch (error: Throwable) {
            showCameraError(error)
        }
    }

    private fun selectCamera(cameraProvider: ProcessCameraProvider): CameraSelector {
        return try {
            if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                CameraSelector.DEFAULT_BACK_CAMERA
            } else {
                CameraSelector.DEFAULT_FRONT_CAMERA
            }
        } catch (_: Throwable) {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    private fun configureCameraControls() {
        val activeCamera = camera ?: return

        activeCamera.cameraInfo.zoomState.observe(this) { zoomState ->
            suppressZoomCallback = true
            zoomSlider.progress = (zoomState.linearZoom * 100).roundToInt().coerceIn(0, 100)
            suppressZoomCallback = false
        }

        val exposureState = activeCamera.cameraInfo.exposureState
        if (exposureState.isExposureCompensationSupported) {
            val range = exposureState.exposureCompensationRange
            exposureSlider.max = range.upper - range.lower
            exposureSlider.progress = exposureState.exposureCompensationIndex - range.lower
            exposureSlider.isEnabled = true
        } else {
            exposureSlider.isEnabled = false
        }
    }

    private fun setZoom(linearZoom: Float) {
        camera?.cameraControl?.setLinearZoom(linearZoom.coerceIn(0f, 1f))
    }

    private fun adjustZoom(delta: Float) {
        val current = zoomSlider.progress / 100f
        setZoom(current + delta)
    }

    private fun setExposureFromProgress(progress: Int) {
        val activeCamera = camera ?: return
        val exposureState = activeCamera.cameraInfo.exposureState
        if (!exposureState.isExposureCompensationSupported) return
        val range = exposureState.exposureCompensationRange
        activeCamera.cameraControl.setExposureCompensationIndex((range.lower + progress).coerceIn(range.lower, range.upper))
    }

    private fun applyDistancePreset() {
        setZoom(0.45f)
        val activeCamera = camera ?: return
        val exposureState = activeCamera.cameraInfo.exposureState
        if (exposureState.isExposureCompensationSupported) {
            suppressExposureCallback = true
            val range = exposureState.exposureCompensationRange
            val neutral = 0.coerceIn(range.lower, range.upper)
            exposureSlider.progress = neutral - range.lower
            suppressExposureCallback = false
            activeCamera.cameraControl.setExposureCompensationIndex(neutral)
        }
        statusText.text = "Preset Longe ativo: use + e - para refinar"
    }

    private fun focusCenter() {
        if (isFrozen) return
        focusAt(previewView.width / 2f, previewView.height / 2f)
    }

    private fun focusAt(x: Float, y: Float) {
        val activeCamera = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
        activeCamera.cameraControl.startFocusAndMetering(action)
        statusText.text = "Foco ajustado"
    }

    private fun toggleFreeze() {
        if (isFrozen) {
            frozenView.visibility = View.GONE
            frozenView.setImageDrawable(null)
            frozenBitmap?.recycle()
            frozenBitmap = null
            isFrozen = false
            freezeButton.text = "Congelar"
            statusText.text = "Camera ao vivo"
            return
        }

        val snapshot = previewView.bitmap
        if (snapshot == null) {
            Toast.makeText(this, "Aguarde a imagem da camera carregar", Toast.LENGTH_SHORT).show()
            return
        }
        frozenBitmap?.recycle()
        frozenBitmap = snapshot
        frozenView.setImageBitmap(snapshot)
        frozenView.visibility = View.VISIBLE
        isFrozen = true
        freezeButton.text = "Ao vivo"
        statusText.text = "Imagem congelada"
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    private fun hideSystemUi() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars())
                controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN
        }
    }

    private fun label(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.rgb(205, 231, 255))
            textSize = 14f
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(2))
        }
    }

    private fun button(text: String, action: () -> Unit): Button {
        return Button(this).apply {
            this.text = text
            textSize = 15f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(34, 78, 122))
            setOnClickListener { action() }
        }
    }

    private fun simpleSeekListener(onProgressChanged: (Int) -> Unit): SeekBar.OnSeekBarChangeListener {
        return object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) onProgressChanged(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        }
    }

    private fun squareButtonParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(dp(48), dp(48))
    }

    private fun LinearLayout.LayoutParams.withTopMargin(value: Int): LinearLayout.LayoutParams {
        topMargin = value
        return this
    }

    private fun LinearLayout.LayoutParams.withStartMargin(value: Int): LinearLayout.LayoutParams {
        marginStart = value
        return this
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    private fun matchParent(): Int = ViewGroup.LayoutParams.MATCH_PARENT
    private fun wrapContent(): Int = ViewGroup.LayoutParams.WRAP_CONTENT

    companion object {
        private const val ZOOM_STEP = 0.05f
    }
}
