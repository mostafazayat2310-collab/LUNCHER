package com.oneui.launcher.util

import android.view.View
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce

object ThemeHelper {

    fun animateSpringScale(view: View, targetScale: Float) {
        val springX = SpringAnimation(view, DynamicAnimation.SCALE_X, targetScale).apply {
            spring.stiffness = SpringForce.STIFFNESS_MEDIUM
            spring.dampingRatio = SpringForce.DAMPING_RATIO_NO_BOUNCY
        }
        val springY = SpringAnimation(view, DynamicAnimation.SCALE_Y, targetScale).apply {
            spring.stiffness = SpringForce.STIFFNESS_MEDIUM
            spring.dampingRatio = SpringForce.DAMPING_RATIO_NO_BOUNCY
        }
        springX.start()
        springY.start()
    }
}
