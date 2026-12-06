package com.fabricallychristmas;

import com.fabricallychristmas.command.ChristmasCommands;
import com.fabricallychristmas.config.ChristmasConfig;
import com.fabricallychristmas.hunt.PresentHunt;
import com.fabricallychristmas.santa.Santa;
import com.fabricallychristmas.wrap.WrappedPresents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Server-side only: no new blocks, items, entities or packets, so players join with a plain vanilla
 * 1.20.1 client. (It also works in singleplayer if installed on the client.)
 */
public class FabricallyChristmas implements ModInitializer {
  public static final String MOD_ID = "fabricallychristmas";
  public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

  private static ChristmasConfig config;

  @Override
  public void onInitialize() {
    reloadConfig();
    CommandRegistrationCallback.EVENT.register(
        (dispatcher, registryAccess, environment) -> ChristmasCommands.register(dispatcher));
    Santa.register();
    PresentHunt.register();
    WrappedPresents.register();
    LOGGER.info("Fabrically Christmas loaded - ho ho ho!");
  }

  public static ChristmasConfig config() {
    return config;
  }

  /** Swap the active config (used by tests). */
  public static void setConfig(ChristmasConfig newConfig) {
    config = newConfig;
  }

  public static void reloadConfig() {
    config = ChristmasConfig.load();
  }
}
