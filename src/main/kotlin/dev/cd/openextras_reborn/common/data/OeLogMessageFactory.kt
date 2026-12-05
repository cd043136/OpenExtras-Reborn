package dev.cd.openextras_reborn.common.data

import org.apache.logging.log4j.message.Message
import org.apache.logging.log4j.message.MessageFactory
import org.apache.logging.log4j.message.ParameterizedMessage
import org.apache.logging.log4j.message.SimpleMessage

/** Prefixes log lines with "[OpenExtras Reborn]". Ported from OpenExtras common.data's log message factory. */
class OeLogMessageFactory : MessageFactory {
    override fun newMessage(message: Any): Message = SimpleMessage("$PREFIX$message")

    override fun newMessage(message: String): Message = SimpleMessage("$PREFIX$message")

    override fun newMessage(message: String, vararg params: Any?): Message = ParameterizedMessage("$PREFIX$message", *params)

    private companion object {
        const val PREFIX = "[OpenExtras Reborn] "
    }
}
