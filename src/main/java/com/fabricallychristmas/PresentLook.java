package com.fabricallychristmas;

import com.fabricallychristmas.config.ChristmasConfig;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SkullBlock;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationPropertyHelper;

/**
 * What a present looks like: a custom player head if {@code presentHeadTexture} is set, otherwise
 * {@code presentFallbackItem} (a red shulker box by default).
 */
public final class PresentLook {
  private PresentLook() {}

  public static boolean hasHeadTexture() {
    String texture = FabricallyChristmas.config().presentHeadTexture;
    return texture != null && !texture.isBlank();
  }

  /** A single present item with no name or contents. */
  public static ItemStack item() {
    ChristmasConfig config = FabricallyChristmas.config();
    if (hasHeadTexture()) {
      ItemStack head = new ItemStack(Items.PLAYER_HEAD);
      head.getOrCreateNbt().put("SkullOwner", skullOwner(config.presentHeadTexture.trim()));
      return head;
    }
    Identifier id = Identifier.tryParse(config.presentFallbackItem.trim());
    Item item = id == null ? Items.AIR : Registries.ITEM.get(id);
    return new ItemStack(item == Items.AIR ? Items.RED_SHULKER_BOX : item);
  }

  /**
   * Places a present block at {@code pos}, turned to face {@code yaw}. Returns false if it
   * couldn't.
   */
  public static boolean placeBlock(ServerWorld world, BlockPos pos, float yaw) {
    ItemStack look = item();
    Block block =
        look.getItem() instanceof BlockItem blockItem
            ? blockItem.getBlock()
            : Blocks.RED_SHULKER_BOX;
    BlockState state = block.getDefaultState();
    if (state.contains(SkullBlock.ROTATION)) {
      state = state.with(SkullBlock.ROTATION, RotationPropertyHelper.fromYaw(yaw + 180f));
    }
    if (!world.setBlockState(pos, state)) return false;
    if (world.getBlockEntity(pos) instanceof SkullBlockEntity skull
        && look.getNbt() != null
        && look.getNbt().contains("SkullOwner", NbtCompound.COMPOUND_TYPE)) {
      skull.setOwner(NbtHelper.toGameProfile(look.getNbt().getCompound("SkullOwner")));
      skull.markDirty();
      world.updateListeners(pos, state, state, Block.NOTIFY_ALL);
    }
    return true;
  }

  private static NbtCompound skullOwner(String texture) {
    NbtCompound owner = new NbtCompound();
    // A stable fake UUID per texture, so identical heads stack together.
    owner.putUuid("Id", UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8)));
    NbtCompound value = new NbtCompound();
    value.putString("Value", texture);
    NbtList textures = new NbtList();
    textures.add(value);
    NbtCompound properties = new NbtCompound();
    properties.put("textures", textures);
    owner.put("Properties", properties);
    return owner;
  }
}
