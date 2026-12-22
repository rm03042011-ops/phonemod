package com.phonemod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Клиент -> сервер: "spin:слот:цвет", "sell:слот:всё", "buy:номер". */
public record ActionPayload(String data) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ActionPayload> TYPE = new CustomPacketPayload.Type<>(PhoneMod.id("action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ActionPayload> CODEC =
			ByteBufCodecs.STRING_UTF8.map(ActionPayload::new, ActionPayload::data).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
