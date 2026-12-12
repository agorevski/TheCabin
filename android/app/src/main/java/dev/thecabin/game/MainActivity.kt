package dev.thecabin.game

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var game: CabinGame
    private lateinit var scene: SceneView
    private lateinit var titleView: TextView
    private lateinit var chapterView: TextView
    private lateinit var narrativeView: TextView
    private lateinit var clueView: TextView
    private lateinit var readoutView: TextView
    private lateinit var feedbackView: TextView
    private lateinit var actionsBox: LinearLayout
    private lateinit var scroll: ScrollView

    private var renderedActions: List<String> = emptyList()
    private var renderedStage = -1
    private var feedback = ""

    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = CabinGame.restore(prefs.getString(KEY_SAVE, null))
        feedback = savedInstanceState?.getString(KEY_FEEDBACK)
            ?: prefs.getString(KEY_FEEDBACK, null).orEmpty()
        setContentView(buildLayout())
        render(announce = false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_FEEDBACK, feedback)
    }

    override fun onPause() {
        super.onPause()
        persist()
    }

    private fun persist() {
        prefs.edit()
            .putString(KEY_SAVE, game.save())
            .putString(KEY_FEEDBACK, feedback)
            .apply()
    }

    private fun buildLayout(): View {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val pad = dp(16)

        scene = SceneView(this).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        chapterView = label("")
        titleView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setTypeface(Typeface.SERIF, Typeface.BOLD)
            setTextColor(WARM)
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }
        narrativeView = body(17f, TEXT).apply { setLineSpacing(0f, 1.2f) }
        clueView = panel(body(15f, CLUE).apply { setTypeface(Typeface.SERIF, Typeface.ITALIC) })
        readoutView = panel(body(15f, READOUT).apply {
            typeface = Typeface.MONOSPACE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        })
        feedbackView = body(15f, MUTED).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        actionsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val restart = Button(this).apply {
            text = "Restart"
            contentDescription = "Restart the game from the beginning"
            minHeight = dp(48)
            setOnClickListener { confirmRestart() }
        }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(chapterView)
            addView(titleView, spaced(4))
            addView(narrativeView, spaced(8))
            addView(label("Clue"), spaced(16))
            addView(clueView, spaced(4))
            addView(label("Readout"), spaced(12))
            addView(readoutView, spaced(4))
            addView(feedbackView, spaced(12))
            addView(actionsBox, spaced(12))
            addView(restart, spaced(24).apply { gravity = Gravity.END })
        }

        scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(controls)
        }

        val root = LinearLayout(this).apply {
            setBackgroundColor(BG)
            if (landscape) {
                orientation = LinearLayout.HORIZONTAL
                addView(scene, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
                addView(scroll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.2f))
            } else {
                orientation = LinearLayout.VERTICAL
                val h = resources.displayMetrics.heightPixels
                val sceneHeight = (h * 0.3f).toInt().coerceIn(dp(120), dp(320))
                addView(scene, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sceneHeight))
                addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            }
        }

        return FrameLayout(this).apply {
            setBackgroundColor(BG)
            addView(root)
            setOnApplyWindowInsetsListener { v, insets ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    v.setPadding(i.left, i.top, i.right, i.bottom)
                } else {
                    @Suppress("DEPRECATION")
                    v.setPadding(
                        insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                        insets.systemWindowInsetRight, insets.systemWindowInsetBottom
                    )
                }
                insets
            }
        }
    }

    private fun render(announce: Boolean) {
        val stageChanged = game.stage != renderedStage
        chapterView.text = if (game.stage < 3) "LAST LIGHT   /   CHAPTER 0${game.stage + 1} OF 03" else "LAST LIGHT   /   EPILOGUE"
        scene.show(game)
        setIfChanged(titleView, game.title)
        setIfChanged(narrativeView, game.narrative)
        setIfChanged(clueView, game.clue)
        setIfChanged(readoutView, game.readout)
        setIfChanged(feedbackView, feedback)
        feedbackView.visibility = if (feedback.isEmpty()) View.GONE else View.VISIBLE
        title = game.title

        val actions = game.actions
        if (actions != renderedActions) {
            val focusedIndex = actionsBox.findFocus()?.tag as? Int
            actionsBox.removeAllViews()
            val columns = if (resources.configuration.screenWidthDp >= 340 &&
                resources.configuration.fontScale <= 1.3f) 2 else 1
            var row = LinearLayout(this)
            actions.forEachIndexed { index, label ->
                if (index % columns == 0) {
                    row = LinearLayout(this)
                    actionsBox.addView(row, spaced(if (index == 0) 0 else 8))
                }
                row.addView(Button(this).apply {
                    tag = index
                    text = label
                    isAllCaps = false
                    minHeight = dp(48)
                    setTextColor(WARM)
                    backgroundTintList = android.content.res.ColorStateList.valueOf(PANEL_EDGE)
                    contentDescription = "Action ${index + 1} of ${actions.size}: $label"
                    setOnClickListener { onAction(index, label) }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index % columns != 0) marginStart = dp(8)
                })
            }
            renderedActions = actions
            focusedIndex?.let { i ->
                actionsBox.findViewWithTag<Button>(i)?.requestFocus()
            }
        }

        if (stageChanged) {
            renderedStage = game.stage
            if (announce) {
                scroll.post { scroll.smoothScrollTo(0, 0) }
                titleView.announceForAccessibility("${game.title}. ${game.narrative}")
            }
        }
    }

    private fun onAction(index: Int, label: String) {
        if (index !in game.actions.indices) return
        val before = game.readout
        game.act(index)
        feedback = "You: $label"
        persist()
        render(announce = true)
        if (game.stage == renderedStage && game.readout == before) {
            feedbackView.announceForAccessibility(game.narrative)
        }
    }

    private fun confirmRestart() {
        AlertDialog.Builder(this)
            .setTitle("Restart The Cabin?")
            .setMessage("Your saved progress will be erased.")
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("Restart") { _, _ ->
                game = CabinGame.restore(null)
                feedback = ""
                persist()
                renderedActions = emptyList()
                renderedStage = -1
                render(announce = true)
            }
            .show()
    }

    private fun setIfChanged(view: TextView, value: String) {
        if (view.text.toString() != value) view.text = value
        if (view !== feedbackView) view.visibility = if (value.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun body(sp: Float, color: Int) = TextView(this).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
    }

    private fun label(text: String) = body(12f, MUTED).apply {
        this.text = text.uppercase()
        letterSpacing = 0.12f
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun panel(view: TextView) = view.apply {
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(PANEL)
            setStroke(dp(1), PANEL_EDGE)
        }
    }

    private fun spaced(topDp: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(topDp) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    private companion object {
        const val PREFS = "cabin"
        const val KEY_SAVE = "save"
        const val KEY_FEEDBACK = "feedback"
        val BG = Color.rgb(16, 14, 18)
        val PANEL = Color.rgb(30, 26, 30)
        val PANEL_EDGE = Color.rgb(70, 56, 44)
        val TEXT = Color.rgb(232, 224, 212)
        val WARM = Color.rgb(255, 196, 120)
        val CLUE = Color.rgb(214, 200, 170)
        val READOUT = Color.rgb(150, 230, 180)
        val MUTED = Color.rgb(170, 160, 150)
    }
}
