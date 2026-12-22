package com.phonemod;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class PhoneScreen extends Screen {
	private static final int W = 204, H = 250;
	private static final int HOME = 0, ROULETTE = 1, SELL = 2, SHOP = 3;
	private static final int SPIN_MS = 4000;
	public static PhoneScreen current;

	private int page = HOME, coins, selected = -1;
	private long pageStart = System.currentTimeMillis(), spinStart, toastStart;
	private float angle, fromAngle, toAngle;
	private boolean waiting, spinning;
	private String toast = "", pending = "";
	private ItemStack betIcon = ItemStack.EMPTY;

	public PhoneScreen(int coins) {
		super(Component.literal("Телефон"));
		this.coins = coins;
	}

	public void receive(int newCoins, String kind, int result, String message) {
		if (kind.equals("spin")) {
			// колесо: 50 секторов, крутим так, чтобы под стрелкой оказался нужный цвет
			int sector;
			do {
				sector = (int) (Math.random() * 50);
			} while (colorOf(sector) != result);
			fromAngle = angle % 360;
			toAngle = 360 * 6 - (sector + 0.5F) * 7.2F;
			spinStart = System.currentTimeMillis();
			spinning = true;
			pending = message;
			coins = newCoins;
		} else {
			coins = newCoins;
			show(message);
		}
		waiting = false;
	}

	private static int colorOf(int sector) {
		if (sector == 0 || sector == 12 || sector == 25 || sector == 37) return 2;
		int greensBefore = sector > 37 ? 4 : sector > 25 ? 3 : sector > 12 ? 2 : 1;
		return (sector - greensBefore) % 2;
	}

	private void show(String message) {
		toast = message;
		toastStart = System.currentTimeMillis();
	}

	private void go(int newPage) {
		page = newPage;
		selected = -1;
		toast = "";
		pageStart = System.currentTimeMillis();
	}

	private float scale() {
		return Math.min(1.0F, (height - 4) / (float) H);
	}

	private float left() {
		return (width - W * scale()) / 2;
	}

	private float top() {
		return (height - H * scale()) / 2;
	}

	private static boolean in(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x + 3, y, x + w - 3, y + 1, color);
		g.fill(x + 1, y + 1, x + w - 1, y + 3, color);
		g.fill(x, y + 3, x + w, y + h - 3, color);
		g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, color);
		g.fill(x + 3, y + h - 1, x + w - 3, y + h, color);
	}

	private void center(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
		g.text(font, s, cx - font.width(s) / 2, y, color, false);
	}

	private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, int color) {
		boolean hover = in(mx, my, x, y, w, h);
		if (hover) round(g, x - 1, y - 1, w + 2, h + 2, 0x88FFFFFF);
		round(g, x, y, w, h, color);
		center(g, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x99000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		long now = System.currentTimeMillis();
		int mx = (int) ((mouseX - left()) / scale());
		int my = (int) ((mouseY - top()) / scale());
		g.pose().pushMatrix();
		g.pose().translate(left(), top());
		g.pose().scale(scale(), scale());

		round(g, -4, -4, W + 8, H + 8, 0xFF05060A);
		g.fillGradient(0, 0, W, H, 0xFF1B1F3A, 0xFF30204F);
		round(g, W / 2 - 24, 1, 48, 6, 0xFF05060A);
		g.text(font, "● " + coins, W - 10 - font.width("● " + coins), 11, 0xFFFFD54A, false);
		if (page != HOME) button(g, mx, my, 6, 8, 30, 14, "<", 0xFF3D4270);

		float t = Math.min(1.0F, (now - pageStart) / 250.0F);
		int slide = (int) ((1 - t) * (1 - t) * 30);
		g.pose().pushMatrix();
		g.pose().translate(0, slide);
		switch (page) {
			case HOME -> home(g, mx, my, now);
			case ROULETTE -> roulette(g, mx, my, now);
			case SELL, SHOP -> market(g, mx, my);
			default -> { }
		}
		g.pose().popMatrix();

		if (!toast.isEmpty() && now - toastStart < 3000) {
			round(g, 6, H - 17, W - 12, 14, 0xF0111322);
			center(g, font.plainSubstrByWidth(toast, W - 16), W / 2, H - 14, 0xFFFFFFFF);
		}
		g.pose().popMatrix();
	}

	private void home(GuiGraphicsExtractor g, int mx, int my, long now) {
		center(g, "Мой телефон", W / 2, 40, 0xFFFFFFFF);
		app(g, mx, my, 34, "Рулетка", 0xFFE0475B, new ItemStack(PhoneMod.PHONE), now);
		app(g, mx, my, 116, "Маркет", 0xFF2FB67C, new ItemStack(PhoneMod.HOUSE_SMALL), now);
	}

	private void app(GuiGraphicsExtractor g, int mx, int my, int x, String name, int color, ItemStack icon, long now) {
		int bob = in(mx, my, x, 80, 54, 54) ? (int) (Math.sin(now / 150.0) * 2) - 2 : 0;
		round(g, x, 80 + bob, 54, 54, color);
		if (name.equals("Рулетка")) {
			g.pose().pushMatrix();
			g.pose().translate(x + 27, 107 + bob);
			g.pose().rotate((now % 6000) / 6000.0F * (float) (Math.PI * 2));
			for (int i = 0; i < 8; i++) {
				g.pose().rotate((float) (Math.PI / 4));
				g.fill(-4, -19, 4, -8, i % 2 == 0 ? 0xFF15151C : 0xFFFFFFFF);
			}
			g.pose().popMatrix();
		} else {
			g.pose().pushMatrix();
			g.pose().translate(x + 11, 91 + bob);
			g.pose().scale(2.0F, 2.0F);
			g.item(icon, 0, 0);
			g.pose().popMatrix();
		}
		center(g, name, x + 27, 140, 0xFFFFFFFF);
	}

	private void roulette(GuiGraphicsExtractor g, int mx, int my, long now) {
		center(g, "Рулетка", W / 2, 11, 0xFFFFFFFF);
		if (spinning) {
			float p = Math.min(1.0F, (now - spinStart) / (float) SPIN_MS);
			float ease = 1 - (1 - p) * (1 - p) * (1 - p);
			angle = fromAngle + (toAngle - fromAngle) * ease;
			if (p >= 1.0F) {
				spinning = false;
				show(pending);
			}
		}
		g.pose().pushMatrix();
		g.pose().translate(W / 2.0F, 78);
		g.pose().rotate((float) Math.toRadians(angle));
		for (int i = 0; i < 50; i++) {
			int c = colorOf(i);
			g.pose().pushMatrix();
			g.pose().rotate((float) Math.toRadians((i + 0.5F) * 7.2F));
			g.fill(-3, -50, 3, -30, c == 0 ? 0xFF15151C : c == 1 ? 0xFFD6334A : 0xFF2ECC71);
			g.pose().popMatrix();
		}
		g.pose().popMatrix();
		for (int i = 0; i < 7; i++) g.fill(W / 2 - 6 + i, 23 + i, W / 2 + 7 - i, 24 + i, 0xFFFFD54A);
		if (!betIcon.isEmpty()) g.item(betIcon, W / 2 - 8, 70);

		grid(g, mx, my, 134);
		boolean ready = selected >= 0 && !spinning && !waiting;
		button(g, mx, my, 8, 212, 60, 18, "Чёрн. 46%", ready ? 0xFF15151C : 0xFF55586E);
		button(g, mx, my, 72, 212, 60, 18, "Красн. 46%", ready ? 0xFFD6334A : 0xFF55586E);
		button(g, mx, my, 136, 212, 60, 18, "Зелён. 8%", ready ? 0xFF1F9E57 : 0xFF55586E);
	}

	private void market(GuiGraphicsExtractor g, int mx, int my) {
		center(g, "Маркетплейс", W / 2, 11, 0xFFFFFFFF);
		button(g, mx, my, 10, 30, 90, 18, "Продать", page == SELL ? 0xFF2FB67C : 0xFF3D4270);
		button(g, mx, my, 104, 30, 90, 18, "Купить", page == SHOP ? 0xFF2FB67C : 0xFF3D4270);
		if (page == SELL) {
			ItemStack stack = selected < 0 ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(selected);
			round(g, 10, 56, 184, 62, 0xFF262A4D);
			if (stack.isEmpty()) {
				center(g, "Выбери предмет ниже", W / 2, 83, 0xFFB9BEDD);
			} else {
				g.pose().pushMatrix();
				g.pose().translate(18, 64);
				g.pose().scale(2.0F, 2.0F);
				g.item(stack, 0, 0);
				g.pose().popMatrix();
				g.text(font, font.plainSubstrByWidth(stack.getHoverName().getString(), 134), 56, 66, 0xFFFFFFFF, false);
				int price = Prices.of(stack);
				g.text(font, price <= 0 ? "Не продаётся" : "Цена: " + price + " за штуку", 56, 82, 0xFFFFD54A, false);
				button(g, mx, my, 18, 100, 80, 14, "Продать 1", 0xFF2F80ED);
				button(g, mx, my, 106, 100, 80, 14, "Всю стопку", 0xFF9B51E0);
			}
			grid(g, mx, my, 134);
		} else {
			String[] names = { "Маленький дом", "Большой дом", "Модерн-особняк", "Спорткар" };
			int[] prices = { 1000, 3000, 6000, 10000 };
			ItemStack[] icons = { new ItemStack(PhoneMod.HOUSE_SMALL), new ItemStack(PhoneMod.HOUSE_BIG),
					new ItemStack(PhoneMod.MANSION), new ItemStack(PhoneMod.CAR) };
			for (int i = 0; i < 4; i++) {
				int y = 56 + i * 43;
				round(g, 10, y, 184, 39, in(mx, my, 10, y, 184, 39) ? 0xFF353A68 : 0xFF262A4D);
				g.pose().pushMatrix();
				g.pose().translate(16, y + 4);
				g.pose().scale(2.0F, 2.0F);
				g.item(icons[i], 0, 0);
				g.pose().popMatrix();
				g.text(font, names[i], 54, y + 8, 0xFFFFFFFF, false);
				g.text(font, "● " + prices[i], 54, y + 23, 0xFFFFD54A, false);
				button(g, mx, my, 140, y + 20, 48, 15, "Купить", coins >= prices[i] ? 0xFF2FB67C : 0xFF55586E);
			}
		}
	}

	/** Инвентарь игрока: 4 ряда по 9, внизу хотбар. */
	private void grid(GuiGraphicsExtractor g, int mx, int my, int y0) {
		for (int i = 0; i < 36; i++) {
			int x = 12 + (i % 9) * 20;
			int y = y0 + (i < 9 ? 3 : i / 9 - 1) * 19;
			round(g, x, y, 19, 18, i == selected ? 0xFFFFD54A : in(mx, my, x, y, 19, 18) ? 0xFF565C92 : 0xFF2C3056);
			ItemStack stack = minecraft.player.getInventory().getItem(i);
			if (!stack.isEmpty()) {
				g.item(stack, x + 1, y + 1);
				g.itemDecorations(font, stack, x + 1, y + 1);
			}
		}
	}

	private int slotAt(double mx, double my, int y0) {
		for (int i = 0; i < 36; i++) {
			if (in(mx, my, 12 + (i % 9) * 20, y0 + (i < 9 ? 3 : i / 9 - 1) * 19, 19, 18)) return i;
		}
		return -1;
	}

	private void action(String data) {
		waiting = true;
		ClientPlayNetworking.send(new ActionPayload(data));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = (event.x() - left()) / scale();
		double my = (event.y() - top()) / scale();
		if (spinning || waiting) return true;
		if (page != HOME && in(mx, my, 6, 8, 30, 14)) {
			betIcon = ItemStack.EMPTY;
			go(HOME);
		} else if (page == HOME) {
			if (in(mx, my, 34, 80, 54, 54)) go(ROULETTE);
			else if (in(mx, my, 116, 80, 54, 54)) go(SELL);
		} else if (page == ROULETTE) {
			int slot = slotAt(mx, my, 134);
			if (slot >= 0) {
				selected = slot;
				betIcon = minecraft.player.getInventory().getItem(slot).copy();
			}
			for (int c = 0; c < 3; c++) {
				if (selected >= 0 && in(mx, my, 8 + c * 64, 212, 60, 18)) {
					betIcon = minecraft.player.getInventory().getItem(selected).copy();
					if (betIcon.isEmpty()) show("Выбери предмет");
					else action("spin:" + selected + ":" + c);
				}
			}
		} else if (in(mx, my, 10, 30, 90, 18)) {
			go(SELL);
		} else if (in(mx, my, 104, 30, 90, 18)) {
			go(SHOP);
		} else if (page == SELL) {
			int slot = slotAt(mx, my, 134);
			if (slot >= 0) selected = slot;
			if (selected >= 0 && in(mx, my, 18, 100, 80, 14)) action("sell:" + selected + ":0");
			if (selected >= 0 && in(mx, my, 106, 100, 80, 14)) action("sell:" + selected + ":1");
		} else {
			for (int i = 0; i < 4; i++) {
				if (in(mx, my, 140, 56 + i * 43 + 20, 48, 15)) action("buy:" + i);
			}
		}
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void removed() {
		if (current == this) current = null;
	}
}
