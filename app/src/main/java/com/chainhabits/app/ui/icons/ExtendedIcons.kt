/*
 * Icon shapes copied from androidx.compose.material:material-icons-extended 1.7.8,
 * Copyright The Android Open Source Project, Apache License 2.0
 * (https://www.apache.org/licenses/LICENSE-2.0).
 */
package com.chainhabits.app.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

// The icons this app uses that material-icons-core does not have. Copied rather than taken
// from material-icons-extended, which holds every Material icon in every style: converting
// all of them for a debug build took about twenty minutes on one core. To add another, copy
// its source from that library in the same way.

val Icons.Filled.AttachMoney: ImageVector by lazy {
    materialIcon(name = "Filled.AttachMoney") {
        materialPath {
            moveTo(11.8f, 10.9f)
            curveToRelative(-2.27f, -0.59f, -3.0f, -1.2f, -3.0f, -2.15f)
            curveToRelative(0.0f, -1.09f, 1.01f, -1.85f, 2.7f, -1.85f)
            curveToRelative(1.78f, 0.0f, 2.44f, 0.85f, 2.5f, 2.1f)
            horizontalLineToRelative(2.21f)
            curveToRelative(-0.07f, -1.72f, -1.12f, -3.3f, -3.21f, -3.81f)
            verticalLineTo(3.0f)
            horizontalLineToRelative(-3.0f)
            verticalLineToRelative(2.16f)
            curveToRelative(-1.94f, 0.42f, -3.5f, 1.68f, -3.5f, 3.61f)
            curveToRelative(0.0f, 2.31f, 1.91f, 3.46f, 4.7f, 4.13f)
            curveToRelative(2.5f, 0.6f, 3.0f, 1.48f, 3.0f, 2.41f)
            curveToRelative(0.0f, 0.69f, -0.49f, 1.79f, -2.7f, 1.79f)
            curveToRelative(-2.06f, 0.0f, -2.87f, -0.92f, -2.98f, -2.1f)
            horizontalLineToRelative(-2.2f)
            curveToRelative(0.12f, 2.19f, 1.76f, 3.42f, 3.68f, 3.83f)
            verticalLineTo(21.0f)
            horizontalLineToRelative(3.0f)
            verticalLineToRelative(-2.15f)
            curveToRelative(1.95f, -0.37f, 3.5f, -1.5f, 3.5f, -3.55f)
            curveToRelative(0.0f, -2.84f, -2.43f, -3.81f, -4.7f, -4.4f)
            close()
        }
    }
}

val Icons.Filled.BarChart: ImageVector by lazy {
    materialIcon(name = "Filled.BarChart") {
        materialPath {
            moveTo(4.0f, 9.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(11.0f)
            horizontalLineToRelative(-4.0f)
            close()
        }
        materialPath {
            moveTo(16.0f, 13.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(7.0f)
            horizontalLineToRelative(-4.0f)
            close()
        }
        materialPath {
            moveTo(10.0f, 4.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(16.0f)
            horizontalLineToRelative(-4.0f)
            close()
        }
    }
}

val Icons.Filled.CleaningServices: ImageVector by lazy {
    materialIcon(name = "Filled.CleaningServices") {
        materialPath {
            moveTo(16.0f, 11.0f)
            horizontalLineToRelative(-1.0f)
            verticalLineTo(3.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            horizontalLineToRelative(-2.0f)
            curveTo(9.9f, 1.0f, 9.0f, 1.9f, 9.0f, 3.0f)
            verticalLineToRelative(8.0f)
            horizontalLineTo(8.0f)
            curveToRelative(-2.76f, 0.0f, -5.0f, 2.24f, -5.0f, 5.0f)
            verticalLineToRelative(7.0f)
            horizontalLineToRelative(18.0f)
            verticalLineToRelative(-7.0f)
            curveTo(21.0f, 13.24f, 18.76f, 11.0f, 16.0f, 11.0f)
            close()
            moveTo(19.0f, 21.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-3.0f)
            curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
            reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
            verticalLineToRelative(3.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-3.0f)
            curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
            reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
            verticalLineToRelative(3.0f)
            horizontalLineTo(9.0f)
            verticalLineToRelative(-3.0f)
            curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
            reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
            verticalLineToRelative(3.0f)
            horizontalLineTo(5.0f)
            verticalLineToRelative(-5.0f)
            curveToRelative(0.0f, -1.65f, 1.35f, -3.0f, 3.0f, -3.0f)
            horizontalLineToRelative(8.0f)
            curveToRelative(1.65f, 0.0f, 3.0f, 1.35f, 3.0f, 3.0f)
            verticalLineTo(21.0f)
            close()
        }
    }
}

val Icons.Filled.ExpandMore: ImageVector by lazy {
    materialIcon(name = "Filled.ExpandMore") {
        materialPath {
            moveTo(16.59f, 8.59f)
            lineTo(12.0f, 13.17f)
            lineTo(7.41f, 8.59f)
            lineTo(6.0f, 10.0f)
            lineToRelative(6.0f, 6.0f)
            lineToRelative(6.0f, -6.0f)
            close()
        }
    }
}

val Icons.Filled.FitnessCenter: ImageVector by lazy {
    materialIcon(name = "Filled.FitnessCenter") {
        materialPath {
            moveTo(20.57f, 14.86f)
            lineTo(22.0f, 13.43f)
            lineTo(20.57f, 12.0f)
            lineTo(17.0f, 15.57f)
            lineTo(8.43f, 7.0f)
            lineTo(12.0f, 3.43f)
            lineTo(10.57f, 2.0f)
            lineTo(9.14f, 3.43f)
            lineTo(7.71f, 2.0f)
            lineTo(5.57f, 4.14f)
            lineTo(4.14f, 2.71f)
            lineTo(2.71f, 4.14f)
            lineToRelative(1.43f, 1.43f)
            lineTo(2.0f, 7.71f)
            lineToRelative(1.43f, 1.43f)
            lineTo(2.0f, 10.57f)
            lineTo(3.43f, 12.0f)
            lineTo(7.0f, 8.43f)
            lineTo(15.57f, 17.0f)
            lineTo(12.0f, 20.57f)
            lineTo(13.43f, 22.0f)
            lineToRelative(1.43f, -1.43f)
            lineTo(16.29f, 22.0f)
            lineToRelative(2.14f, -2.14f)
            lineToRelative(1.43f, 1.43f)
            lineToRelative(1.43f, -1.43f)
            lineToRelative(-1.43f, -1.43f)
            lineTo(22.0f, 16.29f)
            close()
        }
    }
}

val Icons.Filled.Group: ImageVector by lazy {
    materialIcon(name = "Filled.Group") {
        materialPath {
            moveTo(16.0f, 11.0f)
            curveToRelative(1.66f, 0.0f, 2.99f, -1.34f, 2.99f, -3.0f)
            reflectiveCurveTo(17.66f, 5.0f, 16.0f, 5.0f)
            curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
            reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
            close()
            moveTo(8.0f, 11.0f)
            curveToRelative(1.66f, 0.0f, 2.99f, -1.34f, 2.99f, -3.0f)
            reflectiveCurveTo(9.66f, 5.0f, 8.0f, 5.0f)
            curveTo(6.34f, 5.0f, 5.0f, 6.34f, 5.0f, 8.0f)
            reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
            close()
            moveTo(8.0f, 13.0f)
            curveToRelative(-2.33f, 0.0f, -7.0f, 1.17f, -7.0f, 3.5f)
            lineTo(1.0f, 19.0f)
            horizontalLineToRelative(14.0f)
            verticalLineToRelative(-2.5f)
            curveToRelative(0.0f, -2.33f, -4.67f, -3.5f, -7.0f, -3.5f)
            close()
            moveTo(16.0f, 13.0f)
            curveToRelative(-0.29f, 0.0f, -0.62f, 0.02f, -0.97f, 0.05f)
            curveToRelative(1.16f, 0.84f, 1.97f, 1.97f, 1.97f, 3.45f)
            lineTo(17.0f, 19.0f)
            horizontalLineToRelative(6.0f)
            verticalLineToRelative(-2.5f)
            curveToRelative(0.0f, -2.33f, -4.67f, -3.5f, -7.0f, -3.5f)
            close()
        }
    }
}

val Icons.Filled.Inbox: ImageVector by lazy {
    materialIcon(name = "Filled.Inbox") {
        materialPath {
            moveTo(19.0f, 3.0f)
            lineTo(4.99f, 3.0f)
            curveToRelative(-1.11f, 0.0f, -1.98f, 0.89f, -1.98f, 2.0f)
            lineTo(3.0f, 19.0f)
            curveToRelative(0.0f, 1.1f, 0.88f, 2.0f, 1.99f, 2.0f)
            lineTo(19.0f, 21.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(21.0f, 5.0f)
            curveToRelative(0.0f, -1.11f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(19.0f, 15.0f)
            horizontalLineToRelative(-4.0f)
            curveToRelative(0.0f, 1.66f, -1.35f, 3.0f, -3.0f, 3.0f)
            reflectiveCurveToRelative(-3.0f, -1.34f, -3.0f, -3.0f)
            lineTo(4.99f, 15.0f)
            lineTo(4.99f, 5.0f)
            lineTo(19.0f, 5.0f)
            verticalLineToRelative(10.0f)
            close()
        }
    }
}

val Icons.AutoMirrored.Filled.Label: ImageVector by lazy {
    materialIcon(name = "AutoMirrored.Filled.Label", autoMirror = true) {
        materialPath {
            moveTo(17.63f, 5.84f)
            curveTo(17.27f, 5.33f, 16.67f, 5.0f, 16.0f, 5.0f)
            lineTo(5.0f, 5.01f)
            curveTo(3.9f, 5.01f, 3.0f, 5.9f, 3.0f, 7.0f)
            verticalLineToRelative(10.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 1.99f, 2.0f, 1.99f)
            lineTo(16.0f, 19.0f)
            curveToRelative(0.67f, 0.0f, 1.27f, -0.33f, 1.63f, -0.84f)
            lineTo(22.0f, 12.0f)
            lineToRelative(-4.37f, -6.16f)
            close()
        }
    }
}

val Icons.Filled.Palette: ImageVector by lazy {
    materialIcon(name = "Filled.Palette") {
        materialPath {
            moveTo(12.0f, 2.0f)
            curveTo(6.49f, 2.0f, 2.0f, 6.49f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.49f, 10.0f, 10.0f, 10.0f)
            curveToRelative(1.38f, 0.0f, 2.5f, -1.12f, 2.5f, -2.5f)
            curveToRelative(0.0f, -0.61f, -0.23f, -1.2f, -0.64f, -1.67f)
            curveToRelative(-0.08f, -0.1f, -0.13f, -0.21f, -0.13f, -0.33f)
            curveToRelative(0.0f, -0.28f, 0.22f, -0.5f, 0.5f, -0.5f)
            horizontalLineTo(16.0f)
            curveToRelative(3.31f, 0.0f, 6.0f, -2.69f, 6.0f, -6.0f)
            curveTo(22.0f, 6.04f, 17.51f, 2.0f, 12.0f, 2.0f)
            close()
            moveTo(17.5f, 13.0f)
            curveToRelative(-0.83f, 0.0f, -1.5f, -0.67f, -1.5f, -1.5f)
            curveToRelative(0.0f, -0.83f, 0.67f, -1.5f, 1.5f, -1.5f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f)
            curveTo(19.0f, 12.33f, 18.33f, 13.0f, 17.5f, 13.0f)
            close()
            moveTo(14.5f, 9.0f)
            curveTo(13.67f, 9.0f, 13.0f, 8.33f, 13.0f, 7.5f)
            curveTo(13.0f, 6.67f, 13.67f, 6.0f, 14.5f, 6.0f)
            reflectiveCurveTo(16.0f, 6.67f, 16.0f, 7.5f)
            curveTo(16.0f, 8.33f, 15.33f, 9.0f, 14.5f, 9.0f)
            close()
            moveTo(5.0f, 11.5f)
            curveTo(5.0f, 10.67f, 5.67f, 10.0f, 6.5f, 10.0f)
            reflectiveCurveTo(8.0f, 10.67f, 8.0f, 11.5f)
            curveTo(8.0f, 12.33f, 7.33f, 13.0f, 6.5f, 13.0f)
            reflectiveCurveTo(5.0f, 12.33f, 5.0f, 11.5f)
            close()
            moveTo(11.0f, 7.5f)
            curveTo(11.0f, 8.33f, 10.33f, 9.0f, 9.5f, 9.0f)
            reflectiveCurveTo(8.0f, 8.33f, 8.0f, 7.5f)
            curveTo(8.0f, 6.67f, 8.67f, 6.0f, 9.5f, 6.0f)
            reflectiveCurveTo(11.0f, 6.67f, 11.0f, 7.5f)
            close()
        }
    }
}

val Icons.Filled.PauseCircleOutline: ImageVector by lazy {
    materialIcon(name = "Filled.PauseCircleOutline") {
        materialPath {
            moveTo(9.0f, 16.0f)
            horizontalLineToRelative(2.0f)
            lineTo(11.0f, 8.0f)
            lineTo(9.0f, 8.0f)
            verticalLineToRelative(8.0f)
            close()
            moveTo(12.0f, 2.0f)
            curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
            reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
            reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
            close()
            moveTo(12.0f, 20.0f)
            curveToRelative(-4.41f, 0.0f, -8.0f, -3.59f, -8.0f, -8.0f)
            reflectiveCurveToRelative(3.59f, -8.0f, 8.0f, -8.0f)
            reflectiveCurveToRelative(8.0f, 3.59f, 8.0f, 8.0f)
            reflectiveCurveToRelative(-3.59f, 8.0f, -8.0f, 8.0f)
            close()
            moveTo(13.0f, 16.0f)
            horizontalLineToRelative(2.0f)
            lineTo(15.0f, 8.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(8.0f)
            close()
        }
    }
}

val Icons.Filled.PlayCircleOutline: ImageVector by lazy {
    materialIcon(name = "Filled.PlayCircleOutline") {
        materialPath {
            moveTo(10.0f, 16.5f)
            lineToRelative(6.0f, -4.5f)
            lineToRelative(-6.0f, -4.5f)
            verticalLineToRelative(9.0f)
            close()
            moveTo(12.0f, 2.0f)
            curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
            reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
            reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
            close()
            moveTo(12.0f, 20.0f)
            curveToRelative(-4.41f, 0.0f, -8.0f, -3.59f, -8.0f, -8.0f)
            reflectiveCurveToRelative(3.59f, -8.0f, 8.0f, -8.0f)
            reflectiveCurveToRelative(8.0f, 3.59f, 8.0f, 8.0f)
            reflectiveCurveToRelative(-3.59f, 8.0f, -8.0f, 8.0f)
            close()
        }
    }
}

val Icons.Filled.Remove: ImageVector by lazy {
    materialIcon(name = "Filled.Remove") {
        materialPath {
            moveTo(19.0f, 13.0f)
            horizontalLineTo(5.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(14.0f)
            verticalLineToRelative(2.0f)
            close()
        }
    }
}

val Icons.Filled.Restaurant: ImageVector by lazy {
    materialIcon(name = "Filled.Restaurant") {
        materialPath {
            moveTo(11.0f, 9.0f)
            lineTo(9.0f, 9.0f)
            lineTo(9.0f, 2.0f)
            lineTo(7.0f, 2.0f)
            verticalLineToRelative(7.0f)
            lineTo(5.0f, 9.0f)
            lineTo(5.0f, 2.0f)
            lineTo(3.0f, 2.0f)
            verticalLineToRelative(7.0f)
            curveToRelative(0.0f, 2.12f, 1.66f, 3.84f, 3.75f, 3.97f)
            lineTo(6.75f, 22.0f)
            horizontalLineToRelative(2.5f)
            verticalLineToRelative(-9.03f)
            curveTo(11.34f, 12.84f, 13.0f, 11.12f, 13.0f, 9.0f)
            lineTo(13.0f, 2.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(7.0f)
            close()
            moveTo(16.0f, 6.0f)
            verticalLineToRelative(8.0f)
            horizontalLineToRelative(2.5f)
            verticalLineToRelative(8.0f)
            lineTo(21.0f, 22.0f)
            lineTo(21.0f, 2.0f)
            curveToRelative(-2.76f, 0.0f, -5.0f, 2.24f, -5.0f, 4.0f)
            close()
        }
    }
}

val Icons.Filled.School: ImageVector by lazy {
    materialIcon(name = "Filled.School") {
        materialPath {
            moveTo(5.0f, 13.18f)
            verticalLineToRelative(4.0f)
            lineTo(12.0f, 21.0f)
            lineToRelative(7.0f, -3.82f)
            verticalLineToRelative(-4.0f)
            lineTo(12.0f, 17.0f)
            lineToRelative(-7.0f, -3.82f)
            close()
            moveTo(12.0f, 3.0f)
            lineTo(1.0f, 9.0f)
            lineToRelative(11.0f, 6.0f)
            lineToRelative(9.0f, -4.91f)
            verticalLineTo(17.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(9.0f)
            lineTo(12.0f, 3.0f)
            close()
        }
    }
}

val Icons.Filled.SelfImprovement: ImageVector by lazy {
    materialIcon(name = "Filled.SelfImprovement") {
        materialPath {
            moveTo(12.0f, 6.0f)
            moveToRelative(-2.0f, 0.0f)
            arcToRelative(2.0f, 2.0f, 0.0f, true, true, 4.0f, 0.0f)
            arcToRelative(2.0f, 2.0f, 0.0f, true, true, -4.0f, 0.0f)
        }
        materialPath {
            moveTo(21.0f, 16.0f)
            verticalLineToRelative(-2.0f)
            curveToRelative(-2.24f, 0.0f, -4.16f, -0.96f, -5.6f, -2.68f)
            lineToRelative(-1.34f, -1.6f)
            curveTo(13.68f, 9.26f, 13.12f, 9.0f, 12.53f, 9.0f)
            horizontalLineToRelative(-1.05f)
            curveToRelative(-0.59f, 0.0f, -1.15f, 0.26f, -1.53f, 0.72f)
            lineToRelative(-1.34f, 1.6f)
            curveTo(7.16f, 13.04f, 5.24f, 14.0f, 3.0f, 14.0f)
            verticalLineToRelative(2.0f)
            curveToRelative(2.77f, 0.0f, 5.19f, -1.17f, 7.0f, -3.25f)
            verticalLineTo(15.0f)
            lineToRelative(-3.88f, 1.55f)
            curveTo(5.45f, 16.82f, 5.0f, 17.48f, 5.0f, 18.21f)
            curveTo(5.0f, 19.2f, 5.8f, 20.0f, 6.79f, 20.0f)
            horizontalLineTo(9.0f)
            verticalLineToRelative(-0.5f)
            curveToRelative(0.0f, -1.38f, 1.12f, -2.5f, 2.5f, -2.5f)
            horizontalLineToRelative(3.0f)
            curveToRelative(0.28f, 0.0f, 0.5f, 0.22f, 0.5f, 0.5f)
            reflectiveCurveTo(14.78f, 18.0f, 14.5f, 18.0f)
            horizontalLineToRelative(-3.0f)
            curveToRelative(-0.83f, 0.0f, -1.5f, 0.67f, -1.5f, 1.5f)
            verticalLineTo(20.0f)
            horizontalLineToRelative(7.21f)
            curveTo(18.2f, 20.0f, 19.0f, 19.2f, 19.0f, 18.21f)
            curveToRelative(0.0f, -0.73f, -0.45f, -1.39f, -1.12f, -1.66f)
            lineTo(14.0f, 15.0f)
            verticalLineToRelative(-2.25f)
            curveTo(15.81f, 14.83f, 18.23f, 16.0f, 21.0f, 16.0f)
            close()
        }
    }
}

val Icons.Filled.Shower: ImageVector by lazy {
    materialIcon(name = "Filled.Shower") {
        materialPath {
            moveTo(8.0f, 17.0f)
            moveToRelative(-1.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, 2.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, -2.0f, 0.0f)
        }
        materialPath {
            moveTo(12.0f, 17.0f)
            moveToRelative(-1.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, 2.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, -2.0f, 0.0f)
        }
        materialPath {
            moveTo(16.0f, 17.0f)
            moveToRelative(-1.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, 2.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, -2.0f, 0.0f)
        }
        materialPath {
            moveTo(13.0f, 5.08f)
            verticalLineTo(3.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(2.08f)
            curveTo(7.61f, 5.57f, 5.0f, 8.47f, 5.0f, 12.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(14.0f)
            verticalLineToRelative(-2.0f)
            curveTo(19.0f, 8.47f, 16.39f, 5.57f, 13.0f, 5.08f)
            close()
        }
        materialPath {
            moveTo(8.0f, 20.0f)
            moveToRelative(-1.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, 2.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, -2.0f, 0.0f)
        }
        materialPath {
            moveTo(12.0f, 20.0f)
            moveToRelative(-1.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, 2.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, -2.0f, 0.0f)
        }
        materialPath {
            moveTo(16.0f, 20.0f)
            moveToRelative(-1.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, 2.0f, 0.0f)
            arcToRelative(1.0f, 1.0f, 0.0f, true, true, -2.0f, 0.0f)
        }
    }
}

val Icons.Outlined.WarningAmber: ImageVector by lazy {
    materialIcon(name = "Outlined.WarningAmber") {
        materialPath {
            moveTo(12.0f, 5.99f)
            lineTo(19.53f, 19.0f)
            lineTo(4.47f, 19.0f)
            lineTo(12.0f, 5.99f)
            moveTo(12.0f, 2.0f)
            lineTo(1.0f, 21.0f)
            horizontalLineToRelative(22.0f)
            lineTo(12.0f, 2.0f)
            close()
            moveTo(13.0f, 16.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-2.0f)
            close()
            moveTo(13.0f, 10.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(4.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-4.0f)
            close()
        }
    }
}

val Icons.Filled.Work: ImageVector by lazy {
    materialIcon(name = "Filled.Work") {
        materialPath {
            moveTo(20.0f, 6.0f)
            horizontalLineToRelative(-4.0f)
            lineTo(16.0f, 4.0f)
            curveToRelative(0.0f, -1.11f, -0.89f, -2.0f, -2.0f, -2.0f)
            horizontalLineToRelative(-4.0f)
            curveToRelative(-1.11f, 0.0f, -2.0f, 0.89f, -2.0f, 2.0f)
            verticalLineToRelative(2.0f)
            lineTo(4.0f, 6.0f)
            curveToRelative(-1.11f, 0.0f, -1.99f, 0.89f, -1.99f, 2.0f)
            lineTo(2.0f, 19.0f)
            curveToRelative(0.0f, 1.11f, 0.89f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(16.0f)
            curveToRelative(1.11f, 0.0f, 2.0f, -0.89f, 2.0f, -2.0f)
            lineTo(22.0f, 8.0f)
            curveToRelative(0.0f, -1.11f, -0.89f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(14.0f, 6.0f)
            horizontalLineToRelative(-4.0f)
            lineTo(10.0f, 4.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(2.0f)
            close()
        }
    }
}
