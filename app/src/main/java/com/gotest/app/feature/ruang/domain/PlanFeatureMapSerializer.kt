package com.gotest.app.feature.ruang.domain

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * `features` of a Mitra in `GET /akun` (Isi paket, paket-plan 6a.5): feature name to whether the plan includes it.
 * PHP writes an empty map as `[]`, so anything that is not an object reads as no switches (every feature open).
 */
object PlanFeatureMapSerializer : KSerializer<Map<String, Boolean>> {
    private val delegate = MapSerializer(String.serializer(), Boolean.serializer())

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): Map<String, Boolean> {
        val json = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        val element = json.decodeJsonElement() as? JsonObject ?: JsonObject(emptyMap())
        return element
            .mapNotNull { (key, value) ->
                (value as? JsonPrimitive)?.booleanOrNull?.let { key to it }
            }.toMap()
    }

    override fun serialize(
        encoder: Encoder,
        value: Map<String, Boolean>,
    ) = delegate.serialize(encoder, value)
}
