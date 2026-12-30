package com.diamondthrower.client;

import com.diamondthrower.DiamondThrowerMod;
import com.diamondthrower.entity.ModEntityTypes;

import net.fabricmc.api.ClientModInitializer;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Клиентская точка входа: на выделенном сервере этот код не загружается. */
public class DiamondThrowerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntityTypes.DIAMOND_THROWER, DiamondThrowerRenderer::new);
		DiamondThrowerMod.LOGGER.info("Diamond Thrower: client init");
	}
}
