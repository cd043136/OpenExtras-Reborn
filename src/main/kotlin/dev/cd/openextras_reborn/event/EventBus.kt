package dev.cd.openextras_reborn.event

import org.slf4j.LoggerFactory
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.reflect.Modifier
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The mod's event bus. It takes the place of the Forge bus OpenExtras posted to
 * (`MinecraftForge.EVENT_BUS`): objects are registered, their [SubscribeEvent] methods receive the
 * events posted, in [EventPriority] order and then registration order.
 *
 * Unlike Forge, an exception in one handler is logged and the other handlers still run, since
 * many events are posted from the network thread, where an exception would drop the connection.
 */
object EventBus {
    private val logger = LoggerFactory.getLogger("OpenExtras Reborn")

    private class Listener(
        val owner: Any,
        val eventType: Class<*>,
        val priority: EventPriority,
        val receiveCanceled: Boolean,
        val handle: MethodHandle,
        val order: Long,
    )

    private val listeners = CopyOnWriteArrayList<Listener>()
    private val byEventClass = ConcurrentHashMap<Class<*>, List<Listener>>()
    private val cancelable = ConcurrentHashMap<Class<*>, Boolean>()
    private var nextOrder = 0L

    /** Registers every [SubscribeEvent] method of [target]. Registering twice does nothing. */
    @JvmStatic
    @Synchronized
    fun register(target: Any) {
        if (listeners.any { it.owner === target }) return
        val lookup = MethodHandles.lookup()
        var type: Class<*>? = target.javaClass
        val seen = HashSet<String>()
        while (type != null && type != Any::class.java) {
            for (method in type.declaredMethods) {
                val annotation = method.getAnnotation(SubscribeEvent::class.java) ?: continue
                if (Modifier.isStatic(method.modifiers)) continue
                if (!seen.add(method.name + method.parameterTypes.contentToString())) continue
                val params = method.parameterTypes
                require(params.size == 1 && Event::class.java.isAssignableFrom(params[0])) {
                    "@SubscribeEvent method ${type.name}.${method.name} must take exactly one Event"
                }
                method.isAccessible = true
                listeners += Listener(
                    target, params[0], annotation.priority, annotation.receiveCanceled,
                    lookup.unreflect(method).bindTo(target), nextOrder++,
                )
            }
            type = type.superclass
        }
        byEventClass.clear()
    }

    @JvmStatic
    @Synchronized
    fun unregister(target: Any) {
        listeners.removeIf { it.owner === target }
        byEventClass.clear()
    }

    /** Posts [event] to its handlers. Returns whether it ended up cancelled, as Forge's `post` did. */
    @JvmStatic
    fun post(event: Event): Boolean {
        for (listener in listenersFor(event.javaClass)) {
            if (event.isCanceled && !listener.receiveCanceled) continue
            try {
                listener.handle.invoke(event)
            } catch (t: Throwable) {
                logger.error("Error in {} handling {}", listener.owner.javaClass.name, event.javaClass.simpleName, t)
            }
        }
        return event.isCanceled
    }

    internal fun isCancelable(type: Class<*>): Boolean = cancelable.computeIfAbsent(type) {
        var c: Class<*>? = it
        while (c != null) {
            if (c.isAnnotationPresent(Cancelable::class.java)) return@computeIfAbsent true
            c = c.superclass
        }
        false
    }

    private fun listenersFor(type: Class<*>): List<Listener> = byEventClass.computeIfAbsent(type) {
        listeners.filter { l -> l.eventType.isAssignableFrom(type) }
            .sortedWith(compareBy<Listener> { l -> l.priority.ordinal }.thenBy { l -> l.order })
    }
}
