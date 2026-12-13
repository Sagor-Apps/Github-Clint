package dev.sagor.gitx.ui.components.icons

import androidx.compose.ui.graphics.vector.ImageVector

// Git, GitHub, Code, and Developer Icons in Iconsax Broken style
val IconsaxBroken.Code: ImageVector by lazy {
    iconsaxBrokenIcon("Code") { s ->
        brokenStroke(s) {
            moveTo(6.89f, 9f)
            curveTo(7.87f, 9.49f, 8.71f, 10.23f, 9.32f, 11.15f)
            curveTo(9.67f, 11.67f, 9.67f, 12.34f, 9.32f, 12.86f)
            curveTo(8.71f, 13.77f, 7.87f, 14.51f, 6.89f, 15f)
        }
        brokenStroke(s) {
            moveTo(13f, 15f)
            horizontalLineTo(17f)
        }
        brokenStroke(s) {
            moveTo(2f, 13.04f)
            verticalLineTo(15f)
            curveTo(2f, 20f, 4f, 22f, 9f, 22f)
            horizontalLineTo(15f)
            curveTo(20f, 22f, 22f, 20f, 22f, 15f)
            verticalLineTo(9f)
            curveTo(22f, 4f, 20f, 2f, 15f, 2f)
            horizontalLineTo(9f)
            curveTo(4f, 2f, 2f, 4f, 2f, 9f)
        }
    }
}

val IconsaxBroken.CodeBrackets: ImageVector by lazy {
    iconsaxBrokenIcon("CodeBrackets") { s ->
        brokenStroke(s) {
            moveTo(9f, 8f)
            lineTo(4f, 12f)
            lineTo(9f, 16f)
        }
        brokenStroke(s) {
            moveTo(15f, 8f)
            lineTo(20f, 12f)
            lineTo(15f, 16f)
        }
        brokenStroke(s) {
            moveTo(13.5f, 4.5f)
            lineTo(10.5f, 19.5f)
        }
    }
}

val IconsaxBroken.GitBranch: ImageVector by lazy {
    iconsaxBrokenIcon("GitBranch") { s ->
        brokenStroke(s) {
            moveTo(6f, 3f)
            verticalLineTo(15f)
        }
        brokenStroke(s) {
            moveTo(18f, 8.5f)
            curveTo(18f, 12.5f, 14f, 14f, 9f, 14f)
            horizontalLineTo(6f)
        }
        brokenStroke(s) {
            moveTo(6f, 21f)
            arcTo(2.5f, 2.5f, 0f, true, true, 6.01f, 21f)
        }
        brokenStroke(s) {
            moveTo(18f, 3f)
            arcTo(2.5f, 2.5f, 0f, true, true, 17.99f, 3f)
        }
    }
}

val IconsaxBroken.GitMerge: ImageVector by lazy {
    iconsaxBrokenIcon("GitMerge") { s ->
        brokenStroke(s) {
            moveTo(7f, 6f)
            verticalLineTo(17f)
        }
        brokenStroke(s) {
            moveTo(7f, 6.5f)
            curveTo(7f, 11.5f, 11f, 13.5f, 15.5f, 13.5f)
        }
        brokenStroke(s) {
            moveTo(7f, 2.5f)
            arcTo(2f, 2f, 0f, true, true, 6.99f, 2.5f)
        }
        brokenStroke(s) {
            moveTo(7f, 17.5f)
            arcTo(2f, 2f, 0f, true, true, 6.99f, 17.5f)
        }
        brokenStroke(s) {
            moveTo(18f, 11.5f)
            arcTo(2f, 2f, 0f, true, true, 17.99f, 11.5f)
        }
    }
}

val IconsaxBroken.GitPullRequest: ImageVector by lazy {
    iconsaxBrokenIcon("GitPullRequest") { s ->
        brokenStroke(s) {
            moveTo(6f, 8f)
            verticalLineTo(16f)
        }
        brokenStroke(s) {
            moveTo(18f, 16f)
            verticalLineTo(9f)
            curveTo(18f, 6.5f, 16f, 5.5f, 13f, 5.5f)
            horizontalLineTo(11f)
            lineTo(13f, 3.5f)
        }
        brokenStroke(s) {
            moveTo(11f, 5.5f)
            lineTo(13f, 7.5f)
        }
        brokenStroke(s) {
            moveTo(6f, 3f)
            arcTo(2.5f, 2.5f, 0f, true, true, 5.99f, 3f)
        }
        brokenStroke(s) {
            moveTo(6f, 16f)
            arcTo(2.5f, 2.5f, 0f, true, true, 5.99f, 16f)
        }
        brokenStroke(s) {
            moveTo(18f, 16f)
            arcTo(2.5f, 2.5f, 0f, true, true, 17.99f, 16f)
        }
    }
}

val IconsaxBroken.GitCommit: ImageVector by lazy {
    iconsaxBrokenIcon("GitCommit") { s ->
        brokenStroke(s) {
            moveTo(12f, 16f)
            curveTo(14.21f, 16f, 16f, 14.21f, 16f, 12f)
            curveTo(16f, 9.79f, 14.21f, 8f, 12f, 8f)
            curveTo(9.79f, 8f, 8f, 9.79f, 8f, 12f)
        }
        brokenStroke(s) {
            moveTo(2f, 12f)
            horizontalLineTo(8f)
        }
        brokenStroke(s) {
            moveTo(16f, 12f)
            horizontalLineTo(22f)
        }
    }
}

val IconsaxBroken.GitFork: ImageVector by lazy {
    iconsaxBrokenIcon("GitFork") { s ->
        brokenStroke(s) {
            moveTo(6f, 7.5f)
            verticalLineTo(9.5f)
            curveTo(6f, 11.5f, 8f, 12.5f, 12f, 12.5f)
            curveTo(16f, 12.5f, 18f, 11.5f, 18f, 9.5f)
            verticalLineTo(7.5f)
        }
        brokenStroke(s) {
            moveTo(12f, 12.5f)
            verticalLineTo(16.5f)
        }
        brokenStroke(s) {
            moveTo(6f, 3f)
            arcTo(2.2f, 2.2f, 0f, true, true, 5.99f, 3f)
        }
        brokenStroke(s) {
            moveTo(18f, 3f)
            arcTo(2.2f, 2.2f, 0f, true, true, 17.99f, 3f)
        }
        brokenStroke(s) {
            moveTo(12f, 17f)
            arcTo(2.2f, 2.2f, 0f, true, true, 11.99f, 17f)
        }
    }
}

val IconsaxBroken.IssueCircle: ImageVector by lazy {
    iconsaxBrokenIcon("IssueCircle") { s ->
        brokenStroke(s) {
            moveTo(4f, 6f)
            curveTo(2.75f, 7.67f, 2f, 9.75f, 2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
            curveTo(10.57f, 2f, 9.2f, 2.3f, 7.97f, 2.85f)
        }
        brokenStroke(s) {
            moveTo(12f, 12f)
            arcTo(1.2f, 1.2f, 0f, true, true, 11.99f, 12f)
        }
    }
}

val IconsaxBroken.Star: ImageVector by lazy {
    iconsaxBrokenIcon("Star") { s ->
        brokenStroke(s) {
            moveTo(13.73f, 3.51f)
            lineTo(15.49f, 7.03f)
            curveTo(15.73f, 7.52f, 16.37f, 7.99f, 16.91f, 8.08f)
            lineTo(20.1f, 8.61f)
            curveTo(22.14f, 8.95f, 22.62f, 10.43f, 21.15f, 11.89f)
            lineTo(18.67f, 14.37f)
            curveTo(18.25f, 14.79f, 18.02f, 15.6f, 18.15f, 16.18f)
            lineTo(18.86f, 19.25f)
            curveTo(19.42f, 21.68f, 18.13f, 22.62f, 15.98f, 21.35f)
            lineTo(12.99f, 19.58f)
            curveTo(12.45f, 19.26f, 11.56f, 19.26f, 11.01f, 19.58f)
            lineTo(8.02f, 21.35f)
            curveTo(5.88f, 22.62f, 4.58f, 21.67f, 5.14f, 19.25f)
            lineTo(5.85f, 16.18f)
            curveTo(5.98f, 15.6f, 5.75f, 14.79f, 5.33f, 14.37f)
            lineTo(2.85f, 11.89f)
            curveTo(1.39f, 10.43f, 1.86f, 8.95f, 3.9f, 8.61f)
            lineTo(7.09f, 8.08f)
            curveTo(7.62f, 7.99f, 8.26f, 7.52f, 8.5f, 7.03f)
            lineTo(10.26f, 3.51f)
            curveTo(11.22f, 1.6f, 12.78f, 1.6f, 13.73f, 3.51f)
        }
    }
}

val IconsaxBroken.Eye: ImageVector by lazy {
    iconsaxBrokenIcon("Eye") { s ->
        brokenStroke(s) {
            moveTo(14.53f, 9.47f)
            lineTo(9.47f, 14.53f)
        }
        brokenStroke(s) {
            moveTo(15.58f, 12f)
            curveTo(15.58f, 13.98f, 13.98f, 15.58f, 12f, 15.58f)
            curveTo(10.02f, 15.58f, 8.42f, 13.98f, 8.42f, 12f)
            curveTo(8.42f, 10.02f, 10.02f, 8.42f, 12f, 8.42f)
        }
        brokenStroke(s) {
            moveTo(17.82f, 5.77f)
            curveTo(16.07f, 4.45f, 14.07f, 3.73f, 12f, 3.73f)
            curveTo(8.47f, 3.73f, 5.18f, 5.81f, 2.89f, 9.41f)
            curveTo(1.99f, 10.82f, 1.99f, 13.19f, 2.89f, 14.6f)
            curveTo(4.06f, 16.43f, 5.51f, 17.87f, 7.11f, 18.88f)
        }
        brokenStroke(s) {
            moveTo(10.42f, 20.14f)
            curveTo(10.94f, 20.23f, 11.47f, 20.27f, 12f, 20.27f)
            curveTo(15.53f, 20.27f, 18.82f, 18.19f, 21.11f, 14.59f)
            curveTo(22.01f, 13.18f, 22.01f, 10.81f, 21.11f, 9.4f)
        }
    }
}

val IconsaxBroken.Tag: ImageVector by lazy {
    iconsaxBrokenIcon("Tag") { s ->
        brokenStroke(s) {
            moveTo(4.17f, 15.3f)
            lineTo(8.7f, 19.83f)
            curveTo(10.56f, 21.69f, 13.58f, 21.69f, 15.45f, 19.83f)
            lineTo(19.84f, 15.44f)
            curveTo(21.7f, 13.58f, 21.7f, 10.56f, 19.84f, 8.69f)
            lineTo(15.3f, 4.17f)
            curveTo(14.35f, 3.22f, 13.04f, 2.71f, 11.7f, 2.78f)
            lineTo(6.7f, 3.02f)
            curveTo(4.7f, 3.11f, 3.11f, 4.7f, 3.01f, 6.69f)
            lineTo(2.77f, 11.69f)
        }
        brokenStroke(s) {
            moveTo(9.5f, 12f)
            curveTo(10.88f, 12f, 12f, 10.88f, 12f, 9.5f)
            curveTo(12f, 8.12f, 10.88f, 7f, 9.5f, 7f)
            curveTo(8.12f, 7f, 7f, 8.12f, 7f, 9.5f)
        }
    }
}

val IconsaxBroken.FileCode: ImageVector by lazy {
    iconsaxBrokenIcon("FileCode") { s ->
        brokenStroke(s) {
            moveTo(22f, 10f)
            verticalLineTo(15f)
            curveTo(22f, 20f, 20f, 22f, 15f, 22f)
            horizontalLineTo(9f)
            curveTo(4f, 22f, 2f, 20f, 2f, 15f)
            verticalLineTo(9f)
            curveTo(2f, 4f, 4f, 2f, 9f, 2f)
            horizontalLineTo(14f)
        }
        brokenStroke(s) {
            moveTo(22f, 10f)
            horizontalLineTo(18f)
            curveTo(15f, 10f, 14f, 9f, 14f, 6f)
            verticalLineTo(2f)
            lineTo(22f, 10f)
        }
        brokenStroke(s) {
            moveTo(9.5f, 13.5f)
            lineTo(7.5f, 15.5f)
            lineTo(9.5f, 17.5f)
        }
        brokenStroke(s) {
            moveTo(14.5f, 13.5f)
            lineTo(16.5f, 15.5f)
            lineTo(14.5f, 17.5f)
        }
    }
}

val IconsaxBroken.FileText: ImageVector by lazy {
    iconsaxBrokenIcon("FileText") { s ->
        brokenStroke(s) {
            moveTo(22f, 10f)
            verticalLineTo(15f)
            curveTo(22f, 20f, 20f, 22f, 15f, 22f)
            horizontalLineTo(9f)
            curveTo(4f, 22f, 2f, 20f, 2f, 15f)
            verticalLineTo(9f)
            curveTo(2f, 4f, 4f, 2f, 9f, 2f)
            horizontalLineTo(14f)
        }
        brokenStroke(s) {
            moveTo(22f, 10f)
            horizontalLineTo(18f)
            curveTo(15f, 10f, 14f, 9f, 14f, 6f)
            verticalLineTo(2f)
            lineTo(22f, 10f)
        }
        brokenStroke(s) {
            moveTo(7f, 13f)
            horizontalLineTo(13f)
        }
        brokenStroke(s) {
            moveTo(7f, 17f)
            horizontalLineTo(11f)
        }
    }
}

val IconsaxBroken.Terminal: ImageVector by lazy {
    iconsaxBrokenIcon("Terminal") { s ->
        brokenStroke(s) {
            moveTo(2f, 13f)
            verticalLineTo(15f)
            curveTo(2f, 20f, 4f, 22f, 9f, 22f)
            horizontalLineTo(15f)
            curveTo(20f, 22f, 22f, 20f, 22f, 15f)
            verticalLineTo(9f)
            curveTo(22f, 4f, 20f, 2f, 15f, 2f)
            horizontalLineTo(9f)
            curveTo(4f, 2f, 2f, 4f, 2f, 9f)
        }
        brokenStroke(s) {
            moveTo(7f, 9f)
            lineTo(10f, 12f)
            lineTo(7f, 15f)
        }
        brokenStroke(s) {
            moveTo(12f, 15f)
            horizontalLineTo(17f)
        }
    }
}

val IconsaxBroken.Rocket: ImageVector by lazy {
    iconsaxBrokenIcon("Rocket") { s ->
        brokenStroke(s) {
            moveTo(4.5f, 16.5f)
            curveTo(3f, 17.76f, 2.5f, 21.5f, 2.5f, 21.5f)
            curveTo(2.5f, 21.5f, 6.24f, 21f, 7.5f, 19.5f)
            curveTo(8.21f, 18.66f, 8.2f, 17.37f, 7.41f, 16.59f)
            curveTo(6.62f, 15.81f, 5.34f, 15.79f, 4.5f, 16.5f)
        }
        brokenStroke(s) {
            moveTo(12f, 15f)
            lineTo(9f, 12f)
            curveTo(10.5f, 7.5f, 15f, 3.5f, 21f, 3f)
            curveTo(20.5f, 9f, 16.5f, 13.5f, 12f, 15f)
        }
        brokenStroke(s) {
            moveTo(9f, 12f)
            horizontalLineTo(4f)
            lineTo(6.5f, 8.5f)
            horizontalLineTo(10.5f)
        }
        brokenStroke(s) {
            moveTo(12f, 15f)
            verticalLineTo(20f)
            lineTo(15.5f, 17.5f)
            verticalLineTo(13.5f)
        }
    }
}

val IconsaxBroken.Shield: ImageVector by lazy {
    iconsaxBrokenIcon("Shield") { s ->
        brokenStroke(s) {
            moveTo(10.49f, 2.23f)
            lineTo(5.5f, 4.11f)
            curveTo(4.35f, 4.54f, 3.41f, 5.9f, 3.41f, 7.12f)
            verticalLineTo(14.55f)
            curveTo(3.41f, 15.73f, 4.19f, 17.28f, 5.14f, 17.99f)
            lineTo(9.44f, 21.2f)
            curveTo(10.85f, 22.26f, 13.17f, 22.26f, 14.58f, 21.2f)
            lineTo(18.88f, 17.99f)
            curveTo(19.83f, 17.28f, 20.61f, 15.73f, 20.61f, 14.55f)
            verticalLineTo(7.12f)
            curveTo(20.61f, 5.89f, 19.67f, 4.53f, 18.52f, 4.1f)
            lineTo(13.53f, 2.23f)
        }
        brokenStroke(s) {
            moveTo(9.05f, 11.87f)
            lineTo(10.66f, 13.48f)
            lineTo(14.96f, 9.18f)
        }
    }
}

val IconsaxBroken.Key: ImageVector by lazy {
    iconsaxBrokenIcon("Key") { s ->
        brokenStroke(s) {
            moveTo(19.79f, 14.93f)
            curveTo(17.77f, 16.95f, 14.79f, 17.43f, 12.31f, 16.39f)
            lineTo(7.61f, 21.08f)
            curveTo(7.27f, 21.43f, 6.59f, 21.64f, 6.12f, 21.57f)
            lineTo(3.94f, 21.27f)
            curveTo(3.22f, 21.17f, 2.55f, 20.49f, 2.44f, 19.77f)
            lineTo(2.14f, 17.59f)
            curveTo(2.07f, 17.12f, 2.29f, 16.44f, 2.63f, 16.1f)
            lineTo(5.23f, 13.5f)
        }
        brokenStroke(s) {
            moveTo(7.6f, 11.12f)
            curveTo(6.88f, 8.91f, 7.41f, 6.39f, 9.16f, 4.64f)
            curveTo(11.6f, 2.2f, 15.55f, 2.2f, 17.99f, 4.64f)
            curveTo(20.43f, 7.08f, 20.43f, 11.03f, 17.99f, 13.47f)
        }
        brokenStroke(s) {
            moveTo(14.5f, 10.25f)
            arcTo(1.5f, 1.5f, 0f, true, true, 14.49f, 10.25f)
        }
    }
}

val IconsaxBroken.Lock: ImageVector by lazy {
    iconsaxBrokenIcon("Lock") { s ->
        brokenStroke(s) {
            moveTo(6f, 10f)
            verticalLineTo(8f)
            curveTo(6f, 4.69f, 7f, 2f, 12f, 2f)
            curveTo(17f, 2f, 18f, 4.69f, 18f, 8f)
            verticalLineTo(10f)
        }
        brokenStroke(s) {
            moveTo(2f, 17f)
            verticalLineTo(15f)
            curveTo(2f, 11f, 3f, 10f, 7f, 10f)
            horizontalLineTo(17f)
            curveTo(21f, 10f, 22f, 11f, 22f, 15f)
            verticalLineTo(17f)
            curveTo(22f, 21f, 21f, 22f, 17f, 22f)
            horizontalLineTo(7f)
        }
        brokenStroke(s) {
            moveTo(12f, 18.5f)
            arcTo(2.5f, 2.5f, 0f, true, true, 11.99f, 18.5f)
        }
    }
}

val IconsaxBroken.Unlock: ImageVector by lazy {
    iconsaxBrokenIcon("Unlock") { s ->
        brokenStroke(s) {
            moveTo(6f, 10f)
            verticalLineTo(8f)
            curveTo(6f, 4.69f, 7f, 2f, 12f, 2f)
            curveTo(16.5f, 2f, 17.73f, 4.18f, 17.94f, 6.75f)
        }
        brokenStroke(s) {
            moveTo(2f, 17f)
            verticalLineTo(15f)
            curveTo(2f, 11f, 3f, 10f, 7f, 10f)
            horizontalLineTo(17f)
            curveTo(21f, 10f, 22f, 11f, 22f, 15f)
            verticalLineTo(17f)
            curveTo(22f, 21f, 21f, 22f, 17f, 22f)
            horizontalLineTo(7f)
        }
        brokenStroke(s) {
            moveTo(12f, 18.5f)
            arcTo(2.5f, 2.5f, 0f, true, true, 11.99f, 18.5f)
        }
    }
}
