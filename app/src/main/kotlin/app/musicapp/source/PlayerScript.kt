package app.musicapp.source

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.mozilla.javascript.Context
import org.mozilla.javascript.Function
import org.mozilla.javascript.RhinoException
import org.mozilla.javascript.ScriptableObject

/**
 * YouTube's player script. It holds the code that unlocks audio links.
 *
 * Loading takes seconds and a lot of memory, so keep one object for many songs.
 *
 * The way to call the script comes from NewPipeExtractor (YoutubeThrottlingParameterUtils) and
 * yt-dlp/ejs. If YouTube changes the script, look there first.
 */
class PlayerScript(private val source: String) {
    /** Tells YouTube which version of the script will unlock the links. */
    val signatureTimestamp: Int = findSignatureTimestamp(source)

    private val scope: ScriptableObject by lazy(::load)

    /** Returns the unlocked link. Without this YouTube refuses the download or makes it slow. */
    @Synchronized
    fun unlock(audio: OfferedAudio): String {
        val answer = try {
            withRhino { context ->
                val unlock = scope.get(UNLOCK_FUNCTION, scope) as Function
                val signature = audio.lockedSignature.orEmpty()
                val arguments = arrayOf<Any>(audio.url, audio.signatureParameter, signature)
                Context.toString(unlock.call(context, scope, scope, arguments))
            }
        } catch (error: RhinoException) {
            throw AudioNotFoundException("The player script could not unlock the link", error)
        }

        return putKeys(audio, answer)
    }

    /** The answer of the script is "n signature". A key that the link does not need is empty. */
    private fun putKeys(audio: OfferedAudio, answer: String): String {
        val (n, signature) = answer.split(" ")
        val link = audio.url.toHttpUrl().newBuilder()

        if (n.isNotEmpty()) {
            link.setQueryParameter("n", n)
        }

        if (audio.lockedSignature != null) {
            link.setQueryParameter(audio.signatureParameter, signature)
        }

        return link.build().toString()
    }

    private fun load(): ScriptableObject = withRhino { context ->
        val scope = context.initSafeStandardObjects()
        context.evaluateString(scope, prepareScript(source), "player", 1, null)
        scope
    }
}

private const val UNLOCK_FUNCTION = "unlockLink"

private const val SCRIPT_START = "var _yt_player={};(function(g){var window=this;"
private const val SCRIPT_END = "})(_yt_player);"

private val signatureTimestampPattern = Regex("signatureTimestamp[=:](\\d+)")

/** The function that builds a link from an address, a parameter name and a locked signature. */
private val linkFunctionPattern =
    Regex("""([\w$]+)=function\([^)]*\)\{[^\n]*?\.set\("alr","yes"\);\w&&""")

internal fun findSignatureTimestamp(source: String): Int {
    val match = signatureTimestampPattern.find(source)
        ?: throw AudioNotFoundException("No signature timestamp in the player script")

    return match.groupValues[1].toInt()
}

internal fun findLinkFunction(source: String): String {
    val match = linkFunctionPattern.find(source)
        ?: throw AudioNotFoundException("No link function in the player script")

    return match.groupValues[1]
}

/** Opens the script's outer function and adds a small one that we can call. */
private fun prepareScript(source: String): String {
    val linkFunction = findLinkFunction(source)
    val body = source.replace(SCRIPT_START, "").replace(SCRIPT_END, "")

    return FAKE_BROWSER + body + unlockFunction(linkFunction)
}

/** The script expects a browser and stops without these objects. */
private const val FAKE_BROWSER = """
    var g = {};
    globalThis.XMLHttpRequest = { prototype: {} };
    globalThis.location = {
        hash: "", host: "www.youtube.com", hostname: "www.youtube.com",
        href: "https://www.youtube.com/", origin: "https://www.youtube.com",
        password: "", pathname: "/", port: "", protocol: "https:", search: "", username: ""
    };
    globalThis.document = Object.create(null);
    globalThis.navigator = Object.create(null);
    globalThis.self = globalThis;
    globalThis.window = globalThis;
"""

/**
 * The script changes the "n" parameter in one method of its link object. The name of that method
 * is different in every version, but it is the only one that is not constructor, set, get or clone.
 */
private fun unlockFunction(linkFunction: String): String = """
    function $UNLOCK_FUNCTION(address, name, signature) {
        const lockedSignature = signature ? encodeURIComponent(signature) : undefined;
        const link = $linkFunction(address, name, lockedSignature);
        const parent = Object.getPrototypeOf(link);
        const methods = Object.keys(parent).concat(Object.getOwnPropertyNames(parent));
        const known = ["constructor", "set", "get", "clone"];

        for (let i = 0; i < methods.length; i++) {
            if (!known.includes(methods[i])) {
                link[methods[i]]();
                break;
            }
        }

        const newSignature = signature ? decodeURIComponent(link.get(name)) : "";
        return [link.get("n") || "", newSignature].join(" ");
    }
"""

/** Android cannot run the compiled mode of Rhino, only the interpreter. */
private fun <T> withRhino(work: (Context) -> T): T {
    Context.enter().use { context ->
        context.setInterpretedMode(true)
        context.languageVersion = Context.VERSION_ECMASCRIPT
        return work(context)
    }
}
