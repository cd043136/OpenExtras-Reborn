package dev.cd.openextras_reborn.common.exceptions

/*
 * OpenExtras's exceptions (common.exceptions), one class per file there. Not ported:
 * LoadErrorScreenException, Forge's error screen for a Forge version other than 11.15.1.2318
 * (fabric.mod.json's dependencies do that job).
 */

/** A networth lookup failed; the subclasses say why. */
open class NetworthException : Exception()

class InventoryApiDisabledException : NetworthException()

class NetworthClientException : NetworthException()

class NetworthServerException : NetworthException()

class NoProfileFoundException : NetworthException()

class NetworthMessageException(val errorMessage: String = "Unknown Error.") : NetworthException()

class CommandUsageException : RuntimeException("Improper Command Usage", Throwable())

class InvalidPlayerNameException : RuntimeException("Invalid Name", Throwable())

class InvalidProfileNameException : RuntimeException("Improper Profile Name", Throwable())

class HttpResponseCodeException(code: Int) : RuntimeException("Server returned response code $code", Throwable())
