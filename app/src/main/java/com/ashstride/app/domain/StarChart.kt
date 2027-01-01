package com.ashstride.app.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A point on a star chart, in a unit square: x to the right, y downward. */
data class SkyPoint(val x: Float, val y: Float)

/**
 * The celestial beast of one calendar month. [key] names its picture (`assets/art/beasts/<key>.webp`, the animal drawn
 * in white light in the unit square). [path] is the outline of the animal in that picture, traced from the picture itself
 * as one continuous line. The chart places one star per day at equal distances along it, so every month has exactly as many
 * stars as it has days, and the line joining day d-1 to day d runs along the animal ([Constellations.outline]).
 */
class Beast(val month: Int, val name: String, val latin: String, val key: String, val path: List<SkyPoint>) {
    /** The box the animal really occupies inside its picture; the chart zooms to it so the stars get the most room. */
    val frame: SkyFrame = FRAMES[key] ?: SkyFrame(0f, 0f, 1f, 1f)

    private companion object {
        val FRAMES: Map<String, SkyFrame> = mapOf(
            "wolf" to SkyFrame(0.129f, 0.088f, 0.802f, 0.928f),
            "whale" to SkyFrame(0.088f, 0.285f, 0.925f, 0.755f),
            "ram" to SkyFrame(0.155f, 0.129f, 0.824f, 0.888f),
            "bull" to SkyFrame(0.175f, 0.316f, 0.912f, 0.733f),
            "lion" to SkyFrame(0.097f, 0.206f, 0.898f, 0.821f),
            "swan" to SkyFrame(0.103f, 0.142f, 0.926f, 0.842f),
            "scorpion" to SkyFrame(0.179f, 0.101f, 0.912f, 0.857f),
            "pegasus" to SkyFrame(0.147f, 0.029f, 0.841f, 0.911f),
            "eagle" to SkyFrame(0.104f, 0.145f, 0.917f, 0.809f),
            "bear" to SkyFrame(0.148f, 0.298f, 0.899f, 0.754f),
            "hound" to SkyFrame(0.118f, 0.162f, 0.895f, 0.852f),
            "dragon" to SkyFrame(0.176f, 0.113f, 0.904f, 0.924f),
        )
    }
}

/** A box in the unit square of a picture. */
class SkyFrame(val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
    val width: Float get() = x1 - x0
    val height: Float get() = y1 - y0
}

object Constellations {
    private fun path(vararg v: Float): List<SkyPoint> = List(v.size / 2) { SkyPoint(v[it * 2], v[it * 2 + 1]) }

    /** January to December. Real constellations, drawn as animals with their stars joined into one line. */
    val ALL: List<Beast> = listOf(
        Beast(1, "The Wolf", "Lupus", "wolf", path(
        0.148f, 0.804f, 0.178f, 0.768f, 0.194f, 0.740f, 0.200f, 0.716f, 0.205f, 0.669f,
        0.211f, 0.643f, 0.241f, 0.566f, 0.263f, 0.531f, 0.287f, 0.508f, 0.319f, 0.488f,
        0.394f, 0.453f, 0.471f, 0.424f, 0.514f, 0.398f, 0.554f, 0.353f, 0.579f, 0.310f,
        0.581f, 0.292f, 0.569f, 0.270f, 0.571f, 0.258f, 0.610f, 0.230f, 0.648f, 0.180f,
        0.689f, 0.157f, 0.716f, 0.120f, 0.724f, 0.115f, 0.737f, 0.116f, 0.748f, 0.125f,
        0.758f, 0.161f, 0.780f, 0.174f, 0.786f, 0.185f, 0.782f, 0.198f, 0.765f, 0.230f,
        0.755f, 0.264f, 0.761f, 0.354f, 0.757f, 0.401f, 0.739f, 0.495f, 0.711f, 0.561f,
        0.695f, 0.592f, 0.686f, 0.597f, 0.663f, 0.604f, 0.657f, 0.608f, 0.653f, 0.629f,
        0.659f, 0.703f, 0.678f, 0.769f, 0.682f, 0.775f, 0.689f, 0.778f, 0.716f, 0.774f,
        0.726f, 0.776f, 0.737f, 0.784f, 0.739f, 0.795f, 0.730f, 0.804f, 0.687f, 0.821f,
        0.674f, 0.822f, 0.661f, 0.817f, 0.649f, 0.806f, 0.637f, 0.784f, 0.598f, 0.661f,
        0.589f, 0.645f, 0.577f, 0.638f, 0.564f, 0.636f, 0.485f, 0.647f, 0.475f, 0.651f,
        0.470f, 0.656f, 0.452f, 0.708f, 0.406f, 0.767f, 0.393f, 0.797f, 0.397f, 0.821f,
        0.409f, 0.842f, 0.421f, 0.853f, 0.452f, 0.870f,
    )),
        Beast(2, "The Whale", "Cetus", "whale", path(
        0.111f, 0.399f, 0.146f, 0.388f, 0.187f, 0.370f, 0.212f, 0.365f, 0.250f, 0.369f,
        0.299f, 0.386f, 0.360f, 0.387f, 0.386f, 0.393f, 0.395f, 0.405f, 0.392f, 0.413f,
        0.385f, 0.418f, 0.343f, 0.427f, 0.344f, 0.435f, 0.362f, 0.450f, 0.389f, 0.462f,
        0.418f, 0.467f, 0.506f, 0.466f, 0.555f, 0.456f, 0.618f, 0.435f, 0.686f, 0.398f,
        0.766f, 0.348f, 0.833f, 0.315f, 0.860f, 0.305f, 0.882f, 0.301f, 0.898f, 0.304f,
        0.905f, 0.315f, 0.905f, 0.324f, 0.898f, 0.348f, 0.837f, 0.464f, 0.786f, 0.531f,
        0.723f, 0.589f, 0.660f, 0.619f, 0.609f, 0.688f, 0.580f, 0.713f, 0.554f, 0.725f,
        0.543f, 0.722f, 0.540f, 0.713f, 0.573f, 0.657f, 0.574f, 0.648f, 0.570f, 0.639f,
        0.558f, 0.633f, 0.516f, 0.631f, 0.474f, 0.622f, 0.436f, 0.607f, 0.393f, 0.582f,
        0.355f, 0.550f, 0.325f, 0.517f, 0.304f, 0.483f, 0.280f, 0.437f,
    )),
        Beast(3, "The Ram", "Aries", "ram", path(
        0.539f, 0.142f, 0.505f, 0.151f, 0.472f, 0.171f, 0.447f, 0.200f, 0.431f, 0.232f,
        0.426f, 0.264f, 0.430f, 0.299f, 0.443f, 0.325f, 0.468f, 0.358f, 0.467f, 0.376f,
        0.459f, 0.390f, 0.449f, 0.396f, 0.436f, 0.397f, 0.379f, 0.389f, 0.330f, 0.389f,
        0.302f, 0.393f, 0.272f, 0.402f, 0.247f, 0.415f, 0.227f, 0.431f, 0.172f, 0.507f,
        0.170f, 0.526f, 0.187f, 0.564f, 0.203f, 0.630f, 0.198f, 0.707f, 0.203f, 0.775f,
        0.201f, 0.829f, 0.206f, 0.847f, 0.214f, 0.855f, 0.228f, 0.854f, 0.236f, 0.843f,
        0.239f, 0.737f, 0.245f, 0.723f, 0.258f, 0.717f, 0.277f, 0.718f, 0.288f, 0.727f,
        0.312f, 0.817f, 0.320f, 0.834f, 0.327f, 0.840f, 0.335f, 0.842f, 0.347f, 0.835f,
        0.350f, 0.817f, 0.326f, 0.737f, 0.325f, 0.717f, 0.333f, 0.703f, 0.370f, 0.671f,
        0.392f, 0.639f, 0.404f, 0.630f, 0.504f, 0.622f, 0.528f, 0.626f, 0.544f, 0.637f,
        0.555f, 0.654f, 0.556f, 0.664f, 0.552f, 0.673f, 0.533f, 0.697f, 0.504f, 0.718f,
        0.498f, 0.729f, 0.497f, 0.737f, 0.504f, 0.748f, 0.529f, 0.753f, 0.540f, 0.759f,
        0.560f, 0.782f, 0.569f, 0.786f, 0.578f, 0.784f, 0.585f, 0.778f, 0.653f, 0.687f,
        0.663f, 0.667f, 0.664f, 0.644f, 0.657f, 0.623f, 0.637f, 0.590f, 0.634f, 0.571f,
        0.656f, 0.504f, 0.667f, 0.425f, 0.675f, 0.412f, 0.686f, 0.406f, 0.698f, 0.405f,
        0.728f, 0.411f, 0.740f, 0.407f, 0.746f, 0.401f, 0.752f, 0.386f, 0.755f, 0.352f,
        0.795f, 0.299f, 0.805f, 0.271f, 0.809f, 0.240f, 0.806f, 0.217f, 0.797f, 0.197f,
        0.781f, 0.180f, 0.764f, 0.171f, 0.745f, 0.167f, 0.723f, 0.169f, 0.705f, 0.176f,
        0.681f, 0.192f, 0.667f, 0.195f, 0.654f, 0.192f, 0.639f, 0.177f,
    )),
        Beast(4, "The Bull", "Taurus", "bull", path(
        0.870f, 0.713f, 0.862f, 0.697f, 0.856f, 0.658f, 0.867f, 0.630f, 0.868f, 0.614f,
        0.833f, 0.571f, 0.824f, 0.548f, 0.817f, 0.513f, 0.810f, 0.494f, 0.801f, 0.474f,
        0.784f, 0.453f, 0.763f, 0.436f, 0.747f, 0.429f, 0.681f, 0.424f, 0.624f, 0.413f,
        0.554f, 0.377f, 0.518f, 0.351f, 0.494f, 0.340f, 0.454f, 0.332f, 0.393f, 0.344f,
        0.387f, 0.353f, 0.368f, 0.403f, 0.344f, 0.443f, 0.305f, 0.459f, 0.281f, 0.466f,
        0.257f, 0.479f, 0.228f, 0.485f, 0.222f, 0.490f, 0.221f, 0.496f, 0.228f, 0.504f,
        0.257f, 0.509f, 0.267f, 0.517f, 0.297f, 0.566f, 0.306f, 0.601f, 0.322f, 0.616f,
        0.337f, 0.619f, 0.349f, 0.615f, 0.367f, 0.582f, 0.378f, 0.571f, 0.392f, 0.565f,
        0.416f, 0.570f, 0.460f, 0.595f, 0.465f, 0.596f, 0.469f, 0.592f, 0.453f, 0.631f,
        0.457f, 0.656f, 0.470f, 0.669f, 0.508f, 0.684f, 0.524f, 0.703f, 0.531f, 0.707f,
        0.548f, 0.701f, 0.552f, 0.692f, 0.546f, 0.679f, 0.515f, 0.641f, 0.508f, 0.613f,
        0.508f, 0.604f, 0.594f, 0.601f, 0.684f, 0.567f, 0.707f, 0.567f, 0.737f, 0.599f,
        0.748f, 0.616f, 0.750f, 0.629f, 0.737f, 0.647f, 0.707f, 0.660f, 0.682f, 0.699f,
    )),
        Beast(5, "The Lion", "Leo", "lion", path(
        0.146f, 0.617f, 0.131f, 0.609f, 0.121f, 0.599f, 0.114f, 0.583f, 0.111f, 0.565f,
        0.119f, 0.532f, 0.142f, 0.506f, 0.166f, 0.495f, 0.245f, 0.478f, 0.321f, 0.431f,
        0.354f, 0.417f, 0.391f, 0.413f, 0.421f, 0.417f, 0.475f, 0.417f, 0.534f, 0.401f,
        0.547f, 0.390f, 0.559f, 0.364f, 0.581f, 0.338f, 0.609f, 0.294f, 0.633f, 0.269f,
        0.659f, 0.252f, 0.713f, 0.232f, 0.762f, 0.231f, 0.821f, 0.265f, 0.838f, 0.281f,
        0.845f, 0.299f, 0.847f, 0.330f, 0.871f, 0.365f, 0.874f, 0.387f, 0.864f, 0.420f,
        0.860f, 0.465f, 0.834f, 0.495f, 0.818f, 0.541f, 0.789f, 0.572f, 0.779f, 0.589f,
        0.779f, 0.606f, 0.792f, 0.638f, 0.796f, 0.666f, 0.795f, 0.703f, 0.788f, 0.729f,
        0.780f, 0.740f, 0.768f, 0.748f, 0.757f, 0.749f, 0.747f, 0.743f, 0.738f, 0.722f,
        0.746f, 0.694f, 0.746f, 0.683f, 0.740f, 0.674f, 0.729f, 0.666f, 0.675f, 0.656f,
        0.665f, 0.659f, 0.658f, 0.671f, 0.656f, 0.700f, 0.661f, 0.740f, 0.671f, 0.757f,
        0.696f, 0.771f, 0.704f, 0.780f, 0.707f, 0.793f, 0.698f, 0.804f, 0.682f, 0.808f,
        0.653f, 0.806f, 0.639f, 0.801f, 0.625f, 0.791f, 0.614f, 0.771f, 0.603f, 0.711f,
        0.584f, 0.669f, 0.572f, 0.653f, 0.560f, 0.646f, 0.467f, 0.622f, 0.453f, 0.621f,
        0.441f, 0.627f, 0.409f, 0.653f, 0.403f, 0.662f, 0.400f, 0.671f, 0.405f, 0.687f,
        0.420f, 0.705f, 0.456f, 0.719f, 0.463f, 0.724f, 0.467f, 0.732f, 0.466f, 0.744f,
        0.460f, 0.750f, 0.449f, 0.752f, 0.420f, 0.753f, 0.403f, 0.748f, 0.391f, 0.736f,
        0.370f, 0.705f, 0.341f, 0.674f, 0.342f, 0.661f, 0.355f, 0.632f, 0.360f, 0.607f,
    )),
        Beast(6, "The Swan", "Cygnus", "swan", path(
        0.219f, 0.811f, 0.265f, 0.769f, 0.288f, 0.736f, 0.289f, 0.724f, 0.281f, 0.698f,
        0.280f, 0.686f, 0.286f, 0.639f, 0.299f, 0.576f, 0.295f, 0.566f, 0.253f, 0.520f,
        0.204f, 0.440f, 0.184f, 0.401f, 0.167f, 0.344f, 0.147f, 0.306f, 0.143f, 0.274f,
        0.128f, 0.240f, 0.122f, 0.195f, 0.125f, 0.175f, 0.130f, 0.181f, 0.160f, 0.235f,
        0.197f, 0.273f, 0.234f, 0.295f, 0.326f, 0.337f, 0.344f, 0.349f, 0.356f, 0.369f,
        0.386f, 0.448f, 0.402f, 0.467f, 0.419f, 0.474f, 0.434f, 0.474f, 0.452f, 0.467f,
        0.474f, 0.455f, 0.504f, 0.431f, 0.533f, 0.398f, 0.550f, 0.371f, 0.565f, 0.336f,
        0.576f, 0.293f, 0.583f, 0.280f, 0.602f, 0.265f, 0.614f, 0.262f, 0.621f, 0.264f,
        0.625f, 0.277f, 0.616f, 0.310f, 0.527f, 0.456f, 0.512f, 0.499f, 0.514f, 0.514f,
        0.527f, 0.526f, 0.568f, 0.550f, 0.618f, 0.552f, 0.644f, 0.561f, 0.697f, 0.609f,
        0.771f, 0.665f, 0.796f, 0.679f, 0.839f, 0.696f, 0.845f, 0.701f, 0.838f, 0.711f,
        0.828f, 0.716f, 0.785f, 0.714f, 0.755f, 0.727f, 0.713f, 0.719f, 0.685f, 0.729f,
        0.667f, 0.731f, 0.594f, 0.712f, 0.523f, 0.700f, 0.443f, 0.675f, 0.429f, 0.674f,
        0.365f, 0.710f, 0.358f, 0.717f, 0.348f, 0.750f, 0.339f, 0.821f,
    )),
        Beast(7, "The Scorpion", "Scorpius", "scorpion", path(
        0.691f, 0.115f, 0.664f, 0.131f, 0.645f, 0.148f, 0.605f, 0.140f, 0.589f, 0.155f,
        0.574f, 0.187f, 0.567f, 0.229f, 0.568f, 0.254f, 0.579f, 0.284f, 0.560f, 0.294f,
        0.553f, 0.308f, 0.558f, 0.340f, 0.554f, 0.381f, 0.560f, 0.394f, 0.573f, 0.406f,
        0.610f, 0.425f, 0.629f, 0.431f, 0.643f, 0.412f, 0.658f, 0.401f, 0.673f, 0.395f,
        0.688f, 0.395f, 0.714f, 0.407f, 0.733f, 0.431f, 0.738f, 0.455f, 0.732f, 0.480f,
        0.707f, 0.529f, 0.682f, 0.565f, 0.645f, 0.606f, 0.585f, 0.658f, 0.568f, 0.667f,
        0.549f, 0.667f, 0.539f, 0.674f, 0.489f, 0.728f, 0.456f, 0.787f, 0.438f, 0.806f,
        0.429f, 0.809f, 0.408f, 0.808f, 0.389f, 0.811f, 0.318f, 0.806f, 0.296f, 0.814f,
        0.288f, 0.814f, 0.260f, 0.799f, 0.236f, 0.778f, 0.206f, 0.737f, 0.195f, 0.713f,
        0.195f, 0.696f, 0.199f, 0.685f, 0.239f, 0.618f, 0.234f, 0.604f, 0.253f, 0.575f,
        0.271f, 0.568f, 0.290f, 0.584f, 0.317f, 0.583f, 0.326f, 0.588f,
    )),
        Beast(8, "The Winged Horse", "Pegasus", "pegasus", path(
        0.325f, 0.063f, 0.283f, 0.113f, 0.268f, 0.124f, 0.245f, 0.135f, 0.231f, 0.137f,
        0.218f, 0.134f, 0.190f, 0.104f, 0.185f, 0.104f, 0.173f, 0.150f, 0.174f, 0.208f,
        0.190f, 0.260f, 0.228f, 0.323f, 0.271f, 0.377f, 0.367f, 0.477f, 0.384f, 0.505f,
        0.388f, 0.529f, 0.381f, 0.540f, 0.359f, 0.553f, 0.345f, 0.554f, 0.316f, 0.549f,
        0.298f, 0.549f, 0.281f, 0.553f, 0.264f, 0.566f, 0.248f, 0.594f, 0.230f, 0.661f,
        0.208f, 0.698f, 0.205f, 0.710f, 0.212f, 0.719f, 0.225f, 0.723f, 0.238f, 0.720f,
        0.250f, 0.712f, 0.268f, 0.690f, 0.289f, 0.643f, 0.300f, 0.630f, 0.320f, 0.627f,
        0.333f, 0.631f, 0.346f, 0.638f, 0.354f, 0.649f, 0.362f, 0.669f, 0.365f, 0.694f,
        0.359f, 0.714f, 0.336f, 0.746f, 0.333f, 0.760f, 0.335f, 0.778f, 0.369f, 0.870f,
        0.386f, 0.889f, 0.403f, 0.895f, 0.410f, 0.894f, 0.418f, 0.889f, 0.422f, 0.879f,
        0.421f, 0.869f, 0.382f, 0.802f, 0.378f, 0.784f, 0.380f, 0.770f, 0.392f, 0.752f,
        0.444f, 0.714f, 0.468f, 0.685f, 0.479f, 0.677f, 0.496f, 0.672f, 0.558f, 0.668f,
        0.621f, 0.651f, 0.697f, 0.656f, 0.706f, 0.660f, 0.713f, 0.668f, 0.719f, 0.691f,
        0.715f, 0.704f, 0.696f, 0.730f, 0.694f, 0.742f, 0.696f, 0.748f, 0.703f, 0.753f,
        0.712f, 0.751f, 0.720f, 0.745f, 0.759f, 0.692f, 0.767f, 0.668f, 0.768f, 0.647f,
        0.764f, 0.629f, 0.758f, 0.620f, 0.717f, 0.592f, 0.704f, 0.571f, 0.702f, 0.553f,
        0.709f, 0.470f, 0.721f, 0.454f, 0.741f, 0.446f, 0.761f, 0.452f, 0.791f, 0.477f,
        0.800f, 0.481f, 0.810f, 0.480f, 0.818f, 0.474f, 0.824f, 0.459f, 0.814f, 0.417f,
        0.796f, 0.365f, 0.786f, 0.347f, 0.775f, 0.333f, 0.742f, 0.318f, 0.714f, 0.316f,
        0.668f, 0.329f, 0.613f, 0.357f, 0.599f, 0.358f, 0.589f, 0.354f, 0.574f, 0.340f,
        0.563f, 0.302f, 0.551f, 0.283f, 0.511f, 0.235f, 0.465f, 0.200f, 0.450f, 0.177f,
        0.411f, 0.128f,
    )),
        Beast(9, "The Eagle", "Aquila", "eagle", path(
        0.241f, 0.169f, 0.168f, 0.185f, 0.155f, 0.193f, 0.146f, 0.206f, 0.135f, 0.228f,
        0.132f, 0.253f, 0.151f, 0.319f, 0.203f, 0.416f, 0.357f, 0.560f, 0.409f, 0.605f,
        0.420f, 0.620f, 0.426f, 0.634f, 0.426f, 0.643f, 0.421f, 0.654f, 0.405f, 0.667f,
        0.322f, 0.681f, 0.296f, 0.691f, 0.286f, 0.698f, 0.283f, 0.708f, 0.288f, 0.719f,
        0.319f, 0.749f, 0.357f, 0.772f, 0.380f, 0.780f, 0.468f, 0.777f, 0.539f, 0.788f,
        0.568f, 0.786f, 0.576f, 0.782f, 0.583f, 0.772f, 0.597f, 0.721f, 0.609f, 0.704f,
        0.659f, 0.678f, 0.718f, 0.632f, 0.753f, 0.610f, 0.793f, 0.595f, 0.836f, 0.594f,
        0.845f, 0.589f, 0.847f, 0.576f, 0.838f, 0.562f, 0.813f, 0.549f, 0.760f, 0.531f,
        0.750f, 0.520f, 0.746f, 0.503f, 0.750f, 0.492f, 0.766f, 0.472f, 0.816f, 0.420f,
        0.847f, 0.392f, 0.866f, 0.365f, 0.882f, 0.316f, 0.897f, 0.241f, 0.897f, 0.226f,
        0.890f, 0.217f, 0.876f, 0.213f, 0.861f, 0.214f, 0.839f, 0.225f, 0.824f, 0.236f,
        0.790f, 0.273f, 0.743f, 0.309f, 0.620f, 0.469f, 0.598f, 0.486f, 0.576f, 0.495f,
        0.566f, 0.491f, 0.525f, 0.449f, 0.499f, 0.431f, 0.485f, 0.414f, 0.465f, 0.379f,
        0.453f, 0.365f, 0.386f, 0.317f, 0.304f, 0.243f,
    )),
        Beast(10, "The Great Bear", "Ursa Major", "bear", path(
        0.199f, 0.715f, 0.184f, 0.706f, 0.172f, 0.694f, 0.165f, 0.675f, 0.164f, 0.658f,
        0.171f, 0.624f, 0.186f, 0.592f, 0.204f, 0.543f, 0.210f, 0.499f, 0.210f, 0.470f,
        0.217f, 0.436f, 0.235f, 0.402f, 0.261f, 0.372f, 0.306f, 0.339f, 0.339f, 0.323f,
        0.368f, 0.316f, 0.394f, 0.316f, 0.520f, 0.333f, 0.615f, 0.319f, 0.649f, 0.325f,
        0.716f, 0.347f, 0.781f, 0.357f, 0.818f, 0.372f, 0.832f, 0.382f, 0.841f, 0.400f,
        0.856f, 0.438f, 0.880f, 0.477f, 0.880f, 0.488f, 0.878f, 0.496f, 0.870f, 0.504f,
        0.857f, 0.510f, 0.837f, 0.512f, 0.782f, 0.507f, 0.744f, 0.507f, 0.716f, 0.513f,
        0.703f, 0.526f, 0.698f, 0.543f, 0.699f, 0.572f, 0.713f, 0.640f, 0.722f, 0.664f,
        0.731f, 0.679f, 0.760f, 0.697f, 0.768f, 0.705f, 0.769f, 0.715f, 0.760f, 0.724f,
        0.740f, 0.728f, 0.720f, 0.727f, 0.704f, 0.723f, 0.684f, 0.712f, 0.647f, 0.676f,
        0.630f, 0.656f, 0.599f, 0.597f, 0.590f, 0.590f, 0.583f, 0.588f, 0.572f, 0.591f,
        0.564f, 0.598f, 0.544f, 0.636f, 0.536f, 0.663f, 0.535f, 0.674f, 0.539f, 0.688f,
        0.545f, 0.697f, 0.561f, 0.712f, 0.564f, 0.719f, 0.562f, 0.730f, 0.551f, 0.739f,
        0.533f, 0.741f, 0.509f, 0.737f, 0.493f, 0.729f, 0.482f, 0.719f, 0.471f, 0.701f,
        0.462f, 0.676f, 0.455f, 0.618f, 0.451f, 0.612f, 0.445f, 0.608f, 0.438f, 0.610f,
        0.433f, 0.616f, 0.424f, 0.647f, 0.427f, 0.667f, 0.441f, 0.694f, 0.439f, 0.701f,
        0.433f, 0.707f, 0.420f, 0.710f, 0.385f, 0.707f, 0.374f, 0.704f, 0.364f, 0.698f,
        0.350f, 0.672f, 0.339f, 0.613f, 0.332f, 0.605f, 0.325f, 0.603f, 0.306f, 0.612f,
        0.247f, 0.659f, 0.243f, 0.668f, 0.243f, 0.677f, 0.253f, 0.695f, 0.255f, 0.707f,
    )),
        Beast(11, "The Great Hound", "Canis Major", "hound", path(
        0.295f, 0.245f, 0.222f, 0.264f, 0.214f, 0.269f, 0.194f, 0.295f, 0.186f, 0.330f,
        0.189f, 0.356f, 0.197f, 0.370f, 0.251f, 0.404f, 0.283f, 0.414f, 0.299f, 0.412f,
        0.346f, 0.397f, 0.382f, 0.392f, 0.441f, 0.394f, 0.516f, 0.403f, 0.546f, 0.403f,
        0.575f, 0.397f, 0.624f, 0.376f, 0.644f, 0.364f, 0.657f, 0.349f, 0.674f, 0.309f,
        0.707f, 0.263f, 0.714f, 0.245f, 0.723f, 0.207f, 0.733f, 0.197f, 0.746f, 0.200f,
        0.762f, 0.223f, 0.797f, 0.246f, 0.828f, 0.281f, 0.864f, 0.297f, 0.873f, 0.305f,
        0.877f, 0.313f, 0.877f, 0.326f, 0.872f, 0.337f, 0.862f, 0.346f, 0.835f, 0.355f,
        0.783f, 0.360f, 0.769f, 0.369f, 0.762f, 0.382f, 0.757f, 0.414f, 0.743f, 0.458f,
        0.730f, 0.516f, 0.707f, 0.585f, 0.701f, 0.624f, 0.697f, 0.736f, 0.703f, 0.762f,
        0.723f, 0.796f, 0.722f, 0.807f, 0.708f, 0.817f, 0.690f, 0.819f, 0.670f, 0.809f,
        0.657f, 0.791f, 0.651f, 0.770f, 0.648f, 0.733f, 0.659f, 0.644f, 0.653f, 0.630f,
        0.639f, 0.616f, 0.616f, 0.606f, 0.569f, 0.605f, 0.520f, 0.597f, 0.439f, 0.562f,
        0.388f, 0.554f, 0.372f, 0.557f, 0.359f, 0.565f, 0.302f, 0.629f, 0.220f, 0.689f,
        0.193f, 0.714f, 0.180f, 0.732f, 0.171f, 0.753f, 0.166f, 0.776f, 0.167f, 0.802f,
        0.164f, 0.814f, 0.152f, 0.828f, 0.142f, 0.827f, 0.135f, 0.817f, 0.133f, 0.805f,
        0.151f, 0.707f, 0.165f, 0.681f, 0.203f, 0.640f, 0.217f, 0.613f, 0.241f, 0.468f,
    )),
        Beast(12, "The Dragon", "Draco", "dragon", path(
        0.831f, 0.353f, 0.796f, 0.323f, 0.757f, 0.279f, 0.719f, 0.248f, 0.667f, 0.219f,
        0.615f, 0.194f, 0.551f, 0.178f, 0.477f, 0.178f, 0.446f, 0.185f, 0.433f, 0.191f,
        0.399f, 0.223f, 0.353f, 0.289f, 0.307f, 0.327f, 0.292f, 0.349f, 0.262f, 0.379f,
        0.251f, 0.394f, 0.236f, 0.423f, 0.228f, 0.449f, 0.222f, 0.490f, 0.223f, 0.526f,
        0.229f, 0.556f, 0.262f, 0.610f, 0.295f, 0.645f, 0.346f, 0.673f, 0.376f, 0.680f,
        0.400f, 0.682f, 0.433f, 0.677f, 0.500f, 0.645f, 0.576f, 0.585f, 0.627f, 0.550f,
        0.678f, 0.532f, 0.715f, 0.538f, 0.737f, 0.555f, 0.751f, 0.577f, 0.757f, 0.590f,
        0.759f, 0.625f, 0.743f, 0.659f, 0.717f, 0.676f, 0.696f, 0.683f, 0.658f, 0.690f,
        0.507f, 0.705f, 0.483f, 0.710f, 0.464f, 0.719f, 0.451f, 0.733f, 0.440f, 0.765f,
        0.442f, 0.782f, 0.454f, 0.815f, 0.480f, 0.844f, 0.494f, 0.854f, 0.539f, 0.875f,
        0.580f, 0.883f, 0.659f, 0.877f, 0.732f, 0.887f, 0.816f, 0.885f, 0.847f, 0.876f,
        0.898f, 0.840f,
    )),
    )

    /** The beast of a calendar month, 1 = January. */
    fun forMonth(month: Int): Beast = ALL[(month - 1).coerceIn(0, 11)]

    /** How far along its outline each corner of a beast lies. */
    private fun walked(p: List<SkyPoint>): FloatArray {
        val cum = FloatArray(p.size)
        for (i in 1 until p.size) cum[i] = cum[i - 1] + hypot(p[i].x - p[i - 1].x, p[i].y - p[i - 1].y)
        return cum
    }

    private fun pointAt(p: List<SkyPoint>, cum: FloatArray, target: Float): SkyPoint {
        var i = 1
        while (i < p.size - 1 && cum[i] < target) i++
        val seg = cum[i] - cum[i - 1]
        val t = if (seg <= 0f) 0f else ((target - cum[i - 1]) / seg).coerceIn(0f, 1f)
        return SkyPoint(p[i - 1].x + (p[i].x - p[i - 1].x) * t, p[i - 1].y + (p[i].y - p[i - 1].y) * t)
    }

    /**
     * [count] star positions along the beast's outline at equal distances, the first on the start of the stroke and the
     * last on its end. Day d of a month is element d - 1.
     */
    fun starsFor(beast: Beast, count: Int): List<SkyPoint> {
        if (count <= 0) return emptyList()
        val cum = walked(beast.path)
        return List(count) { k -> pointAt(beast.path, cum, if (count == 1) 0f else cum.last() * k / (count - 1)) }
    }

    /**
     * The outline between the stars of a month of [count] days: element i runs from star i to star i + 1 with every corner in
     * between, so a line drawn through it stays on the animal instead of cutting across it.
     */
    fun outline(beast: Beast, count: Int): List<List<SkyPoint>> {
        if (count < 2) return emptyList()
        val p = beast.path
        val cum = walked(p)
        val step = cum.last() / (count - 1)
        val stars = starsFor(beast, count)
        return List(count - 1) { k ->
            val between = p.indices.filter { cum[it] > step * k && cum[it] < step * (k + 1) }.map { p[it] }
            listOf(stars[k]) + between + stars[k + 1]
        }
    }

    /**
     * Where the day number of each star has the most room: one step of length 1 away from the star, to the side that is
     * furthest from the outline and from the other stars, and rather away from the animal than into it.
     */
    fun numberSides(beast: Beast, count: Int): List<SkyPoint> {
        val stars = starsFor(beast, count)
        val f = beast.frame
        val cx = (f.x0 + f.x1) / 2f
        val cy = (f.y0 + f.y1) / 2f
        return stars.mapIndexed { i, s ->
            val away = hypot(s.x - cx, s.y - cy).coerceAtLeast(0.001f)
            (0 until 16).map { k -> SkyPoint(cos(k * PI / 8).toFloat(), sin(k * PI / 8).toFloat()) }.maxBy { d ->
                val at = SkyPoint(s.x + d.x * NUMBER_REACH, s.y + d.y * NUMBER_REACH)
                val line = beast.path.zipWithNext { a, b -> distance(at, a, b) }.min()
                val star = stars.indices.filter { it != i }.minOfOrNull { hypot(stars[it].x - at.x, stars[it].y - at.y) } ?: 1f
                minOf(line, star, NUMBER_REACH) + 0.25f * NUMBER_REACH * (d.x * (s.x - cx) + d.y * (s.y - cy)) / away
            }
        }
    }

    /** About how far a number stands from its star, in the unit square. */
    private const val NUMBER_REACH = 0.036f

    private fun distance(p: SkyPoint, a: SkyPoint, b: SkyPoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / (dx * dx + dy * dy).coerceAtLeast(1e-9f)).coerceIn(0f, 1f)
        return hypot(p.x - a.x - dx * t, p.y - a.y - dy * t)
    }
}

/** How big a star is drawn, like real magnitudes: more steps, brighter star. */
enum class StarMagnitude { SMALL, LARGE, BRILLIANT }

/** What a day looks like in the sky. */
enum class StarState {
    /** Goal met: a lit star. */
    MET,

    /** Repaired with a Mender: a gold star on a gold thread. */
    MENDED,

    /** Goal missed: an unlit outline star. */
    MISSED,

    /** Today, goal not met yet: an unlit star that pulses. */
    PENDING,

    /** Not yet lived: a tiny faint dot. */
    FUTURE,

    /** A day before the ledger begins: a fainter dot still. */
    NO_DATA,
}

class Star(
    val day: Int,
    val date: LocalDate,
    val point: SkyPoint,
    val state: StarState,
    val magnitude: StarMagnitude,
    val steps: Int,
    val isToday: Boolean,
) {
    val lit: Boolean get() = state == StarState.MET || state == StarState.MENDED
}

/** A line between the stars of two consecutive lit days. A mended day makes it a gold thread. */
class StarLink(val from: Int, val to: Int, val gold: Boolean)

/** Pure rules of the star chart (the Streak screen draws, it never decides). */
object StarChart {
    /** From this multiple of the day's goal a star is drawn large (1.5 x goal) ... */
    const val LARGE_PERCENT = 150

    /** ... and from this one brilliant, with diffraction spikes (2 x goal). */
    const val BRILLIANT_PERCENT = 200

    fun magnitude(steps: Int, goal: Int): StarMagnitude {
        if (goal <= 0) return StarMagnitude.SMALL
        val scaled = steps.toLong() * 100L
        return when {
            scaled >= goal.toLong() * BRILLIANT_PERCENT -> StarMagnitude.BRILLIANT
            scaled >= goal.toLong() * LARGE_PERCENT -> StarMagnitude.LARGE
            else -> StarMagnitude.SMALL
        }
    }

    fun stateOf(day: LedgerDay?, date: LocalDate, today: LocalDate): StarState = when {
        date.isAfter(today) -> StarState.FUTURE
        day == null -> if (date == today) StarState.PENDING else StarState.NO_DATA
        day.met -> StarState.MET
        day.mended -> StarState.MENDED
        date == today -> StarState.PENDING
        else -> StarState.MISSED
    }

    /** One star per day of [month], in day order. */
    fun stars(month: YearMonth, byDate: Map<LocalDate, LedgerDay>, today: LocalDate): List<Star> {
        val n = month.lengthOfMonth()
        val points = Constellations.starsFor(Constellations.forMonth(month.monthValue), n)
        return List(n) { i ->
            val date = month.atDay(i + 1)
            val day = byDate[date]
            val state = stateOf(day, date, today)
            Star(
                day = i + 1,
                date = date,
                point = points[i],
                state = state,
                magnitude = if (state == StarState.MET && day != null) magnitude(day.steps, day.goal) else StarMagnitude.SMALL,
                steps = day?.steps ?: 0,
                isToday = date == today,
            )
        }
    }

    /**
     * For every star, the distance (in the unit square) to the nearest other star. The chart draws a star no bigger than
     * this allows, so crowded stretches of an animal get small stars and open ones keep large stars.
     */
    fun nearestGaps(stars: List<Star>): FloatArray = FloatArray(stars.size) { i ->
        var best = Float.MAX_VALUE
        for (j in stars.indices) {
            if (j == i) continue
            val d = hypot(stars[i].point.x - stars[j].point.x, stars[i].point.y - stars[j].point.y)
            if (d < best) best = d
        }
        if (best == Float.MAX_VALUE) 1f else best
    }

    /** Lines joining the star of day d to the star of day d - 1 whenever both days are lit. */
    fun links(stars: List<Star>): List<StarLink> {
        val out = ArrayList<StarLink>()
        for (i in 1 until stars.size) {
            val a = stars[i - 1]
            val b = stars[i]
            if (a.lit && b.lit) out.add(StarLink(i - 1, i, gold = a.state == StarState.MENDED || b.state == StarState.MENDED))
        }
        return out
    }

    /** Index in [stars] of the month's brightest star (most steps on a day that met its goal, earliest on a tie), or null. */
    fun brightest(stars: List<Star>): Int? {
        var best: Int? = null
        for (i in stars.indices) {
            val s = stars[i]
            if (s.state != StarState.MET) continue
            val b = best
            if (b == null || s.steps > stars[b].steps) best = i
        }
        return best
    }

    /** A month whose last day is behind us has its whole beast inked in. */
    fun isFinished(month: YearMonth, today: LocalDate): Boolean = month.atEndOfMonth().isBefore(today)

    fun litCount(stars: List<Star>): Int = stars.count { it.lit }
}
