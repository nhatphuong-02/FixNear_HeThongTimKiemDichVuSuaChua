package com.example.fixnear.ui.review

import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.example.fixnear.R
import kotlin.math.abs

class TechnicianReviewImagesActivity :
    AppCompatActivity() {

    private var images: List<String> = emptyList()

    private var currentPosition = 0

    private var imageLoadVersion = 0

    private lateinit var imageView: ImageView

    private lateinit var tvPosition: TextView

    private lateinit var progress: View

    private lateinit var tvError: TextView

    private lateinit var btnPrevious: Button

    private lateinit var btnNext: Button

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {

        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_technician_review_images
        )

        images = intent
            .getStringArrayListExtra("imageUrls")
            .orEmpty()
            .filter { it.isNotBlank() }
            .distinct()

        if (images.isEmpty()) {

            finish()

            return
        }

        currentPosition =
            (
                    savedInstanceState?.getInt(
                        "currentPosition"
                    ) ?: intent.getIntExtra(
                        "startPosition", 0
                    )
                    ).coerceIn(
                    0, images.lastIndex
                )

        imageView = findViewById(
            R.id.imgReviewFullscreen
        )

        tvPosition = findViewById(
            R.id.tvReviewImagePosition
        )

        progress = findViewById(
            R.id.progressReviewImage
        )

        tvError = findViewById(
            R.id.tvReviewImageError
        )

        btnPrevious = findViewById(
            R.id.btnPreviousReviewImage
        )

        btnNext = findViewById(
            R.id.btnNextReviewImage
        )

        findViewById<View>(
            R.id.btnBackReviewImages
        ).setOnClickListener {

            finish()
        }

        btnPrevious.setOnClickListener {

            previousImage()
        }

        btnNext.setOnClickListener {

            nextImage()
        }

        tvError.setOnClickListener {

            showCurrentImage()
        }

        setupSwipeGesture()

        showCurrentImage()
    }

    private fun setupSwipeGesture() {

        val detector = GestureDetector(
            this,

            object :
                GestureDetector.SimpleOnGestureListener() {

                override fun onDown(
                    e: MotionEvent
                ): Boolean {

                    return true
                }

                override fun onSingleTapUp(
                    e: MotionEvent
                ): Boolean {

                    imageView.performClick()

                    return true
                }

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {

                    if (e1 == null) return false

                    val deltaX = e2.x - e1.x

                    val deltaY = e2.y - e1.y

                    val threshold =
                        60 * resources.displayMetrics.density

                    if (
                        abs(deltaX) < threshold ||
                        abs(deltaX) <= abs(deltaY)
                    ) return false

                    if (deltaX < 0) {

                        nextImage()

                    } else {

                        previousImage()
                    }

                    return true
                }
            }
        )

        imageView.setOnTouchListener { _, event ->

            detector.onTouchEvent(event)

            true
        }
    }

    private fun previousImage() {

        if (currentPosition <= 0) return

        currentPosition--

        showCurrentImage()
    }

    private fun nextImage() {

        if (currentPosition >= images.lastIndex) {
            return
        }

        currentPosition++

        showCurrentImage()
    }

    private fun showCurrentImage() {

        val url = images.getOrNull(
            currentPosition
        ) ?: return

        val version = ++imageLoadVersion

        tvPosition.text =
            "${currentPosition + 1}/${images.size}"

        btnPrevious.isEnabled =
            currentPosition > 0

        btnNext.isEnabled =
            currentPosition < images.lastIndex

        btnPrevious.alpha =
            if (btnPrevious.isEnabled) 1f else 0.4f

        btnNext.alpha =
            if (btnNext.isEnabled) 1f else 0.4f

        progress.visibility = View.VISIBLE

        tvError.visibility = View.GONE

        Glide.with(this)
            .clear(imageView)

        Glide.with(this)
            .load(url)
            .fitCenter()
            .listener(
                object : RequestListener<Drawable> {

                    override fun onLoadFailed(
                        e: GlideException?,
                        model: Any?,
                        target: Target<Drawable>,
                        isFirstResource: Boolean
                    ): Boolean {

                        if (version == imageLoadVersion) {

                            progress.visibility =
                                View.GONE

                            tvError.visibility =
                                View.VISIBLE
                        }

                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable,
                        model: Any,
                        target: Target<Drawable>?,
                        dataSource: DataSource,
                        isFirstResource: Boolean
                    ): Boolean {

                        if (version == imageLoadVersion) {

                            progress.visibility =
                                View.GONE

                            tvError.visibility =
                                View.GONE
                        }

                        return false
                    }
                }
            )
            .into(imageView)
    }

    override fun onSaveInstanceState(
        outState: Bundle
    ) {

        outState.putInt(
            "currentPosition",
            currentPosition
        )

        super.onSaveInstanceState(outState)
    }
}