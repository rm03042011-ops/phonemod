package com.phonemod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Сервер -> клиент: "монеты;вид;результат;сообщение". */
public record StatePayload(String data) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StatePayload> TYPE = new CustomPacketPayload.Type<>(PhoneMod.id("state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StatePayload> CODEC =
			ByteBufCodecs.STRING_UTF8.map(StatePayload::new, StatePayload::data).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
