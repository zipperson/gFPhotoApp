package com.frame.app

import android.app.Application

/**
 * Application entry point. A deliberately thin composition root; app-wide
 * services (camera, pose, storage) are created where they're used.
 */
class FrameApplication : Application()
