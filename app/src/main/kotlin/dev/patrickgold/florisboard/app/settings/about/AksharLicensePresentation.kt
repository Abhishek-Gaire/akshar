/*
 * Copyright (C) 2026 The Akshar Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.patrickgold.florisboard.app.settings.about

/**
 * Pure presentation helper for combining Akshar's Apache-2.0 Section 4(d) NOTICE
 * with the full Apache License 2.0 text inside [ProjectLicenseScreen].
 */
internal object AksharLicensePresentation {
    const val PROJECT_LICENSE_ASSET = "license/project_license.txt"
    const val NOTICE_ASSET = "license/notice.txt"

    fun combineNoticeAndLicense(noticeText: String?, licenseText: String): String {
        val trimmedNotice = noticeText?.trim().orEmpty()
        if (trimmedNotice.isEmpty()) return licenseText
        return buildString {
            appendLine("NOTICE (Apache License 2.0 Section 4(d))")
            appendLine("================================================================================")
            appendLine(trimmedNotice)
            appendLine()
            appendLine("================================================================================")
            appendLine()
            append(licenseText)
        }
    }
}
