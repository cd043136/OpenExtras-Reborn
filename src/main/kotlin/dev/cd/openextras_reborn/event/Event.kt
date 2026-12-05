package dev.cd.openextras_reborn.event

/**
 * Base class of every event on [EventBus], in the shape of the Forge events OpenExtras was written
 * against, so its handlers port over unchanged.
 *
 * An event can be cancelled only if its class, or one of its superclasses, is marked [Cancelable].
 */
open class Event {
    /** Whether this event can be cancelled (see [Cancelable]). */
    val isCancelable: Boolean get() = EventBus.isCancelable(javaClass)

    /**
     * Set by a handler to cancel the event; only allowed when [isCancelable]. Forge's
     * `setCanceled(true)` is `isCanceled = true` (and still `setCanceled` from Java).
     */
    var isCanceled: Boolean = false
        set(value) {
            require(!value || isCancelable) { "Attempted to cancel an uncancelable event ${javaClass.simpleName}" }
            field = value
        }
}

/** Marks an event class (and its subclasses) as cancelable. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class Cancelable

/**
 * Marks a handler method: one parameter, the event type it listens to. It also receives every
 * subclass of that type, as with Forge.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class SubscribeEvent(
    val priority: EventPriority = EventPriority.NORMAL,
    /** Whether the handler still runs after an earlier handler cancelled the event. */
    val receiveCanceled: Boolean = false,
)

/** Handler order: [HIGHEST] runs first. */
enum class EventPriority { HIGHEST, HIGH, NORMAL, LOW, LOWEST }
