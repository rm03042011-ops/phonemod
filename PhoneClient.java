package com.phonemod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class PhoneClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(StatePayload.TYPE, (payload, context) -> {
			String[] a = payload.data().split(";", 4);
			int coins = Integer.parseInt(a[0]);
			context.client().execute(() -> {
				if (a[1].equals("open")) {
					PhoneScreen.current = new PhoneScreen(coins);
					context.client().gui.setScreen(PhoneScreen.current);
				} else if (PhoneScreen.current != null) {
					PhoneScreen.current.receive(coins, a[1], Integer.parseInt(a[2]), a[3]);
				}
			});
		});
	}
}
