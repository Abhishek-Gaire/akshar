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

package dev.patrickgold.florisboard.app.ext

import dev.patrickgold.florisboard.lib.ext.ExtensionComponentName

private const val LEGACY_CORE_EXT_PREFIX = "org.florisboard."
private const val AKSHAR_CORE_EXT_PREFIX = "org.projectakshar."

/**
 * Formats built-in core extension IDs with Akshar branding for user-facing display while keeping
 * internal compatibility IDs intact for serialized subtypes and third-party `.flex` packages.
 */
internal fun formatExtensionDisplayId(id: String): String {
    return if (id.startsWith(LEGACY_CORE_EXT_PREFIX)) {
        AKSHAR_CORE_EXT_PREFIX + id.removePrefix(LEGACY_CORE_EXT_PREFIX)
    } else {
        id
    }
}

/**
 * Formats a built-in extension component name for user-facing display.
 */
internal fun formatExtensionComponentDisplayName(extensionId: String, componentId: String): String {
    return ExtensionComponentName(formatExtensionDisplayId(extensionId), componentId).toString()
}
