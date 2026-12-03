package com.example.anchorauto;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public class AnchorAutoClient implements ClientModInitializer {

    private static final int GLOWSTONE_SLOT = 7; // hotbar slot 8 (0-indexed)
    private static final int EXPLODE_SLOT   = 4; // hotbar slot 5 (0-indexed)

    private enum Stage { IDLE, CHARGE, EXPLODE }

    private Stage stage = Stage.IDLE;
    private BlockPos anchorPos = null;
    private int waitTicks = 0;

    @Override
    public void onInitializeClient() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient() || hand != Hand.MAIN_HAND) return ActionResult.PASS;
            if (!player.getStackInHand(hand).isOf(Items.RESPAWN_ANCHOR)) return ActionResult.PASS;

            BlockPos clicked = hit.getBlockPos();
            BlockPos target = world.getBlockState(clicked).isReplaceable()
                    ? clicked
                    : clicked.offset(hit.getSide());

            anchorPos = target;
            stage = Stage.CHARGE;
            waitTicks = 0;
            return ActionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient mc) {
        if (stage == Stage.IDLE) return;
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            reset();
            return;
        }

        // Wait for the anchor to actually appear (give up after ~10 ticks)
        if (!mc.world.getBlockState(anchorPos).isOf(Blocks.RESPAWN_ANCHOR)) {
            if (++waitTicks > 10) reset();
            return;
        }

        BlockHitResult hit = new BlockHitResult(
                Vec3d.ofCenter(anchorPos), Direction.UP, anchorPos, false);

        switch (stage) {
            case CHARGE -> {
                mc.player.getInventory().setSelectedSlot(GLOWSTONE_SLOT);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                stage = Stage.EXPLODE;
            }
            case EXPLODE -> {
                mc.player.getInventory().setSelectedSlot(EXPLODE_SLOT);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                reset();
            }
            default -> {}
        }
    }

    private void reset() {
        stage = Stage.IDLE;
        anchorPos = null;
        waitTicks = 0;
    }
}
