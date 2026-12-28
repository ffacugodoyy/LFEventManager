package com.lowfire.eventmanager.command;

import com.lowfire.eventmanager.LFEventManager;
import com.lowfire.eventmanager.model.EventStatus;
import com.lowfire.eventmanager.model.GameEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class OrderCommand implements CommandExecutor, TabCompleter {

    private final LFEventManager plugin;

    public OrderCommand(LFEventManager plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("lfem.director") && !sender.hasPermission("lfem.admin")) {
            sender.sendMessage(Component.text("No tienes permiso (lfem.director) para usar /order.", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            List<GameEvent> waiting = plugin.getEventManager().getWaitingOrderEvents();
            if (waiting.isEmpty()) {
                sender.sendMessage(Component.text("No hay ningún evento en estado WAITING_ORDER.", NamedTextColor.GRAY));
                return true;
            }
            if (waiting.size() == 1) {
                GameEvent ev = waiting.get(0);
                plugin.getEventManager().releaseOrder(ev);
                sender.sendMessage(Component.text("Orden confirmada. Continuando evento '" + ev.getName() + "'.", NamedTextColor.GREEN));
                return true;
            }
            sender.sendMessage(Component.text("Hay varios eventos esperando orden. Selecciona uno:", NamedTextColor.GOLD));
            for (GameEvent ev : waiting) {
                sender.sendMessage(Component.text(" - " + ev.getName() + " (#" + ev.getWaitingMarkerId() + ") ", NamedTextColor.YELLOW)
                        .append(Component.text("[CONFIRMAR /order " + ev.getName() + " " + ev.getWaitingMarkerId() + "]", NamedTextColor.GREEN)
                                .clickEvent(ClickEvent.runCommand("/order " + ev.getName() + " " + ev.getWaitingMarkerId()))));
            }
            return true;
        }

        GameEvent event = plugin.getEventManager().getEvent(args[0]);
        if (event == null) {
            sender.sendMessage(Component.text("Evento no encontrado. Uso correcto: /order <evento> [marker_id]", NamedTextColor.RED));
            return true;
        }
        if (event.getStatus() != EventStatus.WAITING_ORDER) {
            sender.sendMessage(Component.text("El evento '" + event.getName() + "' no está en WAITING_ORDER (estado actual: " + event.getStatus() + ").", NamedTextColor.YELLOW));
            return true;
        }

        if (args.length >= 2) {
            try {
                int expectedId = Integer.parseInt(args[1]);
                if (event.getWaitingMarkerId() != expectedId) {
                    sender.sendMessage(Component.text("Protección activada: '" + event.getName() + "' está frenado en #" + event.getWaitingMarkerId() + ", no en #" + expectedId + ".", NamedTextColor.RED));
                    return true;
                }
            } catch (NumberFormatException e) {
                sender.sendMessage(Component.text("Uso correcto: /order <evento> [marker_id]", NamedTextColor.RED));
                return true;
            }
        }

        plugin.getEventManager().releaseOrder(event);
        sender.sendMessage(Component.text("Orden confirmada. Continuando evento '" + event.getName() + "'.", NamedTextColor.GREEN));
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return plugin.getEventManager().getWaitingOrderEvents().stream()
                    .map(GameEvent::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase()))
                    .toList();
        }
        if (args.length == 2) {
            GameEvent ev = plugin.getEventManager().getEvent(args[0]);
            if (ev != null && ev.getStatus() == EventStatus.WAITING_ORDER) {
                return List.of(String.valueOf(ev.getWaitingMarkerId()));
            }
        }
        return List.of();
    }
}
