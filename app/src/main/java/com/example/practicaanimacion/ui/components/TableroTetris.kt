package com.example.practicaanimacion.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.os.SystemClock
import android.animation.ValueAnimator
import com.example.practicaanimacion.models.EstadoJuego
import com.example.practicaanimacion.models.Square

class TableroTetris(context: Context?, attrs: AttributeSet?) : View(context, attrs) {

    private var estadoActual: EstadoJuego? = null
    private val anchoTablero = 10
    private val altoTablero = 20
    private val tamanioCelda = 100f
    var theme = 0
    private var feedback: List<String> = emptyList()
    private var feedbackStart = 0L
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    fun mostrarFeedback(messages: List<String>) {
        feedback = messages
        feedbackStart = SystemClock.elapsedRealtime()
        invalidate()
        announceForAccessibility(messages.joinToString(". "))
    }

    private val pincel = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
        color = Color.BLACK
    }

    private val pincelCuadricula = Paint().apply {
        color = Color.argb(16, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }

    private val pincelFantasma = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = Color.argb(128, 255, 255, 255)
    }


    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        invalidate()
    }

    fun actualizarEstado(estado: EstadoJuego) {
        this.estadoActual = estado
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(GameTheme.background(theme))

        val scaleX = width.toFloat() / (anchoTablero * tamanioCelda)
        val scaleY = height.toFloat() / (altoTablero * tamanioCelda)
        val scale = minOf(scaleX, scaleY)

        val boardWidth = anchoTablero * tamanioCelda * scale
        val boardHeight = altoTablero * tamanioCelda * scale

        canvas.save()
        canvas.translate((width - boardWidth) / 2f, (height - boardHeight) / 2f)
        canvas.scale(scale, scale)

        dibujarCuadricula(canvas)

        estadoActual?.let { estado ->

            dibujarTablero(canvas, estado.tableroActual)

            estado.sombraPieza?.forEach { square ->
                // Guardar el color original para configurarlo semitransparente
                val themedColor = GameTheme.color(square.color, theme)
                pincelFantasma.color = Color.argb(80, Color.red(themedColor), Color.green(themedColor), Color.blue(themedColor))
                // Dibujar el interior
                pincelFantasma.style = Paint.Style.FILL
                canvas.drawRect(square.x + 2, square.y + 2, square.x + Square.ANCHO_CUADRADO - 2, square.y + Square.ALTO_CUADRADO - 2, pincelFantasma)
                // Dibujar el borde
                pincelFantasma.style = Paint.Style.STROKE
                pincelFantasma.color = Color.argb(180, Color.red(themedColor), Color.green(themedColor), Color.blue(themedColor))
                canvas.drawRect(square.x + 2, square.y + 2, square.x + Square.ANCHO_CUADRADO - 2, square.y + Square.ALTO_CUADRADO - 2, pincelFantasma)
            }

            estado.piezaActual?.let { pieza ->
                pieza.obtenerCuadrados().forEach { drawThemed(canvas, it) }
            }
        }
        pincel.style = Paint.Style.STROKE
        pincel.strokeWidth = 4f
        pincel.color = GameTheme.swatches(theme).first()
        canvas.drawRect(1f, 1f, anchoTablero * tamanioCelda - 1f, altoTablero * tamanioCelda - 1f, pincel)
        
        canvas.restore()
        if (feedback.isNotEmpty()) {
            val elapsed = SystemClock.elapsedRealtime() - feedbackStart
            if (elapsed < 1400) {
                val reduceMotion = android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()
                textPaint.textSize = 20 * resources.displayMetrics.scaledDensity
                textPaint.alpha = if (reduceMotion) 255 else (255 * (1f - (elapsed - 1000).coerceAtLeast(0) / 400f)).toInt().coerceIn(0, 255)
                val offset = if (reduceMotion) 0f else elapsed / 1400f * 30 * resources.displayMetrics.density
                feedback.forEachIndexed { index, text ->
                    canvas.drawText(text, width / 2f, height * .4f + index * textPaint.textSize * 1.25f - offset, textPaint)
                }
                postInvalidateOnAnimation()
            } else feedback = emptyList()
        }
    }

    private fun dibujarTablero(canvas: Canvas, tableroActual: Array<Array<Square?>>) {
        for (y in tableroActual.indices) {
            for (x in tableroActual[y].indices) {
                tableroActual[y][x]?.let { drawThemed(canvas, it) }
            }
        }
    }

    private fun drawThemed(canvas: Canvas, square: Square) {
        // Copia de dibujo: no cambia los colores del modelo ni de las piezas guardadas.
        val color = GameTheme.color(square.color, theme)
        val left = square.x + 2f
        val top = square.y + 2f
        val right = square.x + Square.ANCHO_CUADRADO - 2f
        val bottom = square.y + Square.ALTO_CUADRADO - 2f
        pincel.style = Paint.Style.FILL
        pincel.color = color
        canvas.drawRect(left, top, right, bottom, pincel)
        pincel.color = Color.argb(90, 255, 255, 255)
        canvas.drawRect(left, top, right, top + 10f, pincel)
        canvas.drawRect(left, top, left + 10f, bottom, pincel)
        pincel.color = Color.argb(100, 0, 0, 0)
        canvas.drawRect(left, bottom - 10f, right, bottom, pincel)
        canvas.drawRect(right - 10f, top, right, bottom, pincel)
        pincel.style = Paint.Style.STROKE
        pincel.strokeWidth = 2f
        pincel.color = Color.argb(170, 0, 0, 0)
        canvas.drawRect(left, top, right, bottom, pincel)
    }

    private fun dibujarCuadricula(canvas: Canvas) {
        for (y in 0..altoTablero) {
            canvas.drawLine(
                0f,
                y * tamanioCelda,
                anchoTablero * tamanioCelda,
                y * tamanioCelda,
                pincelCuadricula
            )
        }
        for (x in 0..anchoTablero) {
            canvas.drawLine(
                x * tamanioCelda,
                0f,
                x * tamanioCelda,
                altoTablero * tamanioCelda,
                pincelCuadricula
            )
        }
    }


}
