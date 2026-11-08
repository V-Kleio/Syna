package com.lgtm.core.network

/**
 * Marks low-level pieces of :core:network (the raw transport) that are NOT part of the
 * public contract in plan section 3. They can change at any time.
 *
 * Only debug tools (like the T1 test screen) should opt in with @OptIn(InternalSynaApi::class).
 * M2 and M3 code should use SynaNetwork / IdentityManager instead.
 */
@RequiresOptIn(
    message = "Raw transport API for debugging only. Use SynaNetwork instead.",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
annotation class InternalSynaApi
