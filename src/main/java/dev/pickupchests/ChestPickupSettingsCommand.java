package dev.pickupchests;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.auth.ServerAuthManager;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.modules.interaction.components.CarriedBlock;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.concurrent.CompletionException;

final class ChestPickupSettingsCommand extends AbstractPlayerCommand {
    static final String UI_PATH = "Pages/PickUpChests/Settings.ui";
    static final String SERVER_SETTINGS_PERMISSION = "pickupchests.settings.server";
    private final PickUpChestsPlugin plugin;

    ChestPickupSettingsCommand(PickUpChestsPlugin plugin) {
        super("pickupchests", "Choose how to pick up chests, containers and stations, and which action to use.");
        this.plugin = plugin;
        requireNoPermission();
    }

    @Override
    protected void execute(CommandContext context, Store<EntityStore> store, Ref<EntityStore> ref,
                           PlayerRef playerRef, World world) {
        store.getComponent(ref, Player.getComponentType()).getPageManager()
                .openCustomPage(ref, store, new SettingsPage(playerRef, plugin));
    }

    static final class SettingsEvent {
        static final BuilderCodec<SettingsEvent> CODEC = BuilderCodec
                .builder(SettingsEvent.class, SettingsEvent::new)
                .append(new KeyedCodec<>("Action", Codec.STRING),
                        (event, value) -> event.action = value, event -> event.action).add()
                .build();
        private String action;
    }

    private static final class SettingsPage extends InteractiveCustomUIPage<SettingsEvent> {
        private final PickUpChestsPlugin plugin;
        private boolean typesPage;
        private boolean serverSettings;

        SettingsPage(PlayerRef playerRef, PickUpChestsPlugin plugin) {
            super(playerRef, CustomPageLifetime.CanDismiss, SettingsEvent.CODEC);
            this.plugin = plugin;
        }

        @Override
        public void build(Ref<EntityStore> ref, UICommandBuilder commands, UIEventBuilder events,
                          Store<EntityStore> store) {
            commands.append(UI_PATH);
            updateSelection(commands, ChestPickupSettings.get(store, ref));
            for (String action : new String[]{"Inventory", "Carry", "Interact", "Secondary", "Close",
                    "Types", "Back", "PersonalTypes", "ServerTypes", "VanillaChests", "VanillaStorage",
                    "ModStorage", "VanillaStations", "ModStations"}) {
                events.addEventBinding(CustomUIEventBindingType.Activating, "#" + action,
                        EventData.of("Action", action));
            }
        }

        @Override
        public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, SettingsEvent event) {
            if ("Close".equals(event.action)) {
                close();
                return;
            }
            if ("Types".equals(event.action) || "Back".equals(event.action)
                    || "PersonalTypes".equals(event.action) || "ServerTypes".equals(event.action)) {
                if ("ServerTypes".equals(event.action) && !canEditServerSettings()) {
                    playerRef.sendMessage(Message.raw("You do not have permission to change server pickup settings."));
                    sendUpdate();
                    return;
                }
                typesPage = !"Back".equals(event.action);
                if ("PersonalTypes".equals(event.action) || "Types".equals(event.action)) {
                    serverSettings = false;
                } else if ("ServerTypes".equals(event.action)) {
                    serverSettings = true;
                }
                var commands = new UICommandBuilder();
                updateSelection(commands, ChestPickupSettings.get(store, ref));
                sendUpdate(commands);
                return;
            }
            var carried = store.getComponent(ref, CarriedBlock.getComponentType());
            if (ChestCarrySystem.isCarryingChest(carried)) {
                playerRef.sendMessage(Message.raw("Put down the " + ChestPickupSystem.noun(carried)
                        + " before changing pickup settings."));
                sendUpdate();
                return;
            }
            var current = ChestPickupSettings.get(store, ref);
            var kind = switch (event.action == null ? "" : event.action) {
                case "VanillaChests" -> PickupKind.VANILLA_CHEST;
                case "VanillaStorage" -> PickupKind.VANILLA_STORAGE;
                case "ModStorage" -> PickupKind.MOD_STORAGE;
                case "VanillaStations" -> PickupKind.VANILLA_STATION;
                case "ModStations" -> PickupKind.MOD_STATION;
                default -> null;
            };
            if (kind != null && typesPage) {
                if (serverSettings) {
                    if (!canEditServerSettings()) {
                        playerRef.sendMessage(Message.raw("You do not have permission to change server pickup settings."));
                    } else {
                        try {
                            plugin.toggleServerSetting(kind);
                        } catch (CompletionException error) {
                            plugin.getLogger().atWarning().log("Could not save server pickup settings: " + error);
                            playerRef.sendMessage(Message.raw("Could not save server pickup settings; no change was applied."));
                        }
                    }
                } else {
                    current = current.toggle(kind);
                    store.putComponent(ref, ChestPickupSettings.getComponentType(), current);
                }
                var commands = new UICommandBuilder();
                updateSelection(commands, current);
                sendUpdate(commands);
                return;
            }
            var next = switch (event.action == null ? "" : event.action) {
                case "Inventory" -> current.withControls(false, current.secondaryAction());
                case "Carry" -> current.withControls(true, current.secondaryAction());
                case "Interact" -> current.withControls(current.carryInHands(), false);
                case "Secondary" -> current.withControls(current.carryInHands(), true);
                default -> null;
            };
            if (next == null) {
                playerRef.sendMessage(Message.raw("Unknown pickup setting. Reopen /pickupchests and try again."));
                sendUpdate();
                return;
            }
            store.putComponent(ref, ChestPickupSettings.getComponentType(), next);
            var commands = new UICommandBuilder();
            updateSelection(commands, next);
            sendUpdate(commands);
        }

        /** Checks the permission on every server-setting event. */
        private boolean canEditServerSettings() {
            var auth = ServerAuthManager.getInstance();
            return (auth.isSingleplayer() && auth.isOwner(playerRef.getUuid()))
                    || playerRef.hasPermission(SERVER_SETTINGS_PERMISSION);
        }

        /** Refreshes the current page and shows both personal and server restrictions. */
        private void updateSelection(UICommandBuilder commands, ChestPickupSettings settings) {
            if (serverSettings && !canEditServerSettings()) {
                serverSettings = false;
            }
            commands.set("#PersonalContent.Visible", !typesPage);
            commands.set("#TypesContent.Visible", typesPage);
            commands.set("#ServerTypes.Visible", canEditServerSettings());
            commands.set("#Inventory.Text", settings.carryInHands() ? "Inventory" : "Inventory (selected)");
            commands.set("#Carry.Text", settings.carryInHands() ? "Carry in hands (selected)" : "Carry in hands");
            commands.set("#Interact.Text", settings.secondaryAction()
                    ? "Crouch + Interact" : "Crouch + Interact (selected)");
            commands.set("#Secondary.Text", settings.secondaryAction()
                    ? "Crouch + Secondary (selected)" : "Crouch + Secondary");
            commands.set("#PersonalTypes.Text", serverSettings ? "Personal" : "Personal (selected)");
            commands.set("#ServerTypes.Text", serverSettings ? "Server (selected)" : "Server");
            commands.set("#TypesDescription.Text", serverSettings
                    ? "Server rules apply to everyone. Changes are saved immediately."
                    : "Your choices apply only to you. Server rules can still block pickup.");
            updateType(commands, "VanillaChests", "Vanilla chests", PickupKind.VANILLA_CHEST, settings);
            updateType(commands, "VanillaStorage", "Vanilla storage", PickupKind.VANILLA_STORAGE, settings);
            updateType(commands, "ModStorage", "Mod storage", PickupKind.MOD_STORAGE, settings);
            updateType(commands, "VanillaStations", "Vanilla stations", PickupKind.VANILLA_STATION, settings);
            updateType(commands, "ModStations", "Mod stations", PickupKind.MOD_STATION, settings);
        }

        /** Shows the selected scope and any server restriction on a pickup type. */
        private void updateType(UICommandBuilder commands, String id, String label, PickupKind kind,
                                ChestPickupSettings settings) {
            var rules = PickupRules.current();
            boolean enabled = serverSettings ? rules.configured(kind) : settings.enabled(kind);
            String restriction = kind.isStation() && PickupRules.stationsDelegated()
                    ? " (handled by Pick Up Stations)"
                    : !serverSettings && !rules.configured(kind) ? " (disabled by server)" : "";
            commands.set("#" + id + ".Text", label + ": " + (enabled ? "On" : "Off") + restriction);
        }
    }
}
