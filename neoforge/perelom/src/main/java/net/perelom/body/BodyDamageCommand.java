package net.perelom.body;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.Arrays;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(bus = Bus.GAME)
public class BodyDamageCommand {
   private static final SuggestionProvider<CommandSourceStack> SUGGEST_BODY_PARTS = (var0, var1) -> SharedSuggestionProvider.suggest(
      Arrays.stream(BodyPart.values()).map(Enum::name), var1
   );
   private static final SuggestionProvider<CommandSourceStack> SUGGEST_INJURIES = (var0, var1) -> SharedSuggestionProvider.suggest(
      Arrays.stream(InjuryType.values()).map(Enum::name), var1
   );

   @SubscribeEvent
   public static void register(RegisterCommandsEvent var0) {
      CommandDispatcher var1 = var0.getDispatcher();
      var1.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                    "bodydamage"
                                 )
                                 .requires(var0x -> var0x.hasPermission(2)))
                              .then(
                                 Commands.literal("set")
                                    .then(
                                       Commands.argument("part", StringArgumentType.word())
                                          .suggests(SUGGEST_BODY_PARTS)
                                          .then(
                                             ((RequiredArgumentBuilder)Commands.argument("injury", StringArgumentType.word())
                                                   .suggests(SUGGEST_INJURIES)
                                                   .executes(
                                                      var0x -> executeSet(
                                                         (CommandSourceStack)var0x.getSource(),
                                                         StringArgumentType.getString(var0x, "part"),
                                                         StringArgumentType.getString(var0x, "injury"),
                                                         1.0F
                                                      )
                                                   ))
                                                .then(
                                                   Commands.argument("severity", FloatArgumentType.floatArg(0.0F, 100.0F))
                                                      .executes(
                                                         var0x -> executeSet(
                                                            (CommandSourceStack)var0x.getSource(),
                                                            StringArgumentType.getString(var0x, "part"),
                                                            StringArgumentType.getString(var0x, "injury"),
                                                            FloatArgumentType.getFloat(var0x, "severity")
                                                         )
                                                      )
                                                )
                                          )
                                    )
                              ))
                           .then(
                              Commands.literal("scratch")
                                 .then(
                                    Commands.argument("part", StringArgumentType.word())
                                       .suggests(SUGGEST_BODY_PARTS)
                                       .executes(
                                          var0x -> executeSet(
                                             (CommandSourceStack)var0x.getSource(), StringArgumentType.getString(var0x, "part"), "SCRATCH", 1.0F
                                          )
                                       )
                                 )
                           ))
                        .then(
                           Commands.literal("bite")
                              .then(
                                 Commands.argument("part", StringArgumentType.word())
                                    .suggests(SUGGEST_BODY_PARTS)
                                    .executes(
                                       var0x -> executeSet((CommandSourceStack)var0x.getSource(), StringArgumentType.getString(var0x, "part"), "BITE", 1.0F)
                                    )
                              )
                        ))
                     .then(
                        Commands.literal("fracture")
                           .then(
                              Commands.argument("part", StringArgumentType.word())
                                 .suggests(SUGGEST_BODY_PARTS)
                                 .executes(
                                    var0x -> executeSet((CommandSourceStack)var0x.getSource(), StringArgumentType.getString(var0x, "part"), "FRACTURE", 1.0F)
                                 )
                           )
                     ))
                  .then(
                     Commands.literal("clear")
                        .then(
                           Commands.argument("part", StringArgumentType.word())
                              .suggests(SUGGEST_BODY_PARTS)
                              .executes(var0x -> executeClear((CommandSourceStack)var0x.getSource(), StringArgumentType.getString(var0x, "part")))
                        )
                  ))
               .then(Commands.literal("clearall").executes(var0x -> executeClearAll((CommandSourceStack)var0x.getSource()))))
            .then(Commands.literal("list").executes(var0x -> executeList((CommandSourceStack)var0x.getSource())))
      );
   }

   private static int executeSet(CommandSourceStack var0, String var1, String var2, float var3) {
      ServerPlayer var4 = var0.getPlayer();
      if (var4 == null) {
         return 0;
      } else {
         BodyPart var5 = BodyPart.fromString(var1);
         if (var5 == null) {
            var0.sendFailure(Component.translatable("command.perelom.unknown_part", new Object[]{var1}));
            return 0;
         } else {
            InjuryType var6 = InjuryType.fromString(var2);
            BodyDamageAPI.setInjury(var4, var5, var6, var3);
            var0.sendSuccess(() -> Component.translatable("command.perelom.set", new Object[]{var5.name(), var6.name()}), true);
            return 1;
         }
      }
   }

   private static int executeClear(CommandSourceStack var0, String var1) {
      ServerPlayer var2 = var0.getPlayer();
      if (var2 == null) {
         return 0;
      }

      BodyPart var3 = BodyPart.fromString(var1);
      if (var3 == null) {
         return 0;
      }

      BodyDamageAPI.clearInjury(var2, var3);
      var0.sendSuccess(() -> Component.translatable("command.perelom.cleared_part", new Object[]{var3.name()}), true);
      return 1;
   }

   private static int executeClearAll(CommandSourceStack var0) {
      ServerPlayer var1 = var0.getPlayer();
      if (var1 == null) {
         return 0;
      }

      for (BodyPart var5 : BodyPart.values()) {
         BodyDamageAPI.clearInjury(var1, var5);
      }

      var0.sendSuccess(() -> Component.translatable("command.perelom.cleared_all"), true);
      return 1;
   }

   private static int executeList(CommandSourceStack var0) {
      ServerPlayer var1 = var0.getPlayer();
      if (var1 == null) {
         return 0;
      }

      var0.sendSuccess(() -> Component.translatable("command.perelom.list_header"), false);
      boolean var2 = false;

      for (BodyPart var6 : BodyPart.values()) {
         BodyPartData var7 = BodyDamageAPI.getPartData(var1, var6);
         if (var7 != null && var7.hasInjury()) {
            var2 = true;
            var0.sendSuccess(() -> Component.translatable("command.perelom.list_entry", new Object[]{var6.name(), var7.getInjuryType().name()}), false);
         }
      }

      if (!var2) {
         var0.sendSuccess(() -> Component.translatable("command.perelom.all_healthy"), false);
      }

      return 1;
   }
}
