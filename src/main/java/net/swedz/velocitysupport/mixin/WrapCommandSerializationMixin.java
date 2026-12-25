package net.swedz.velocitysupport.mixin;

import com.mojang.brigadier.arguments.ArgumentType;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.swedz.velocitysupport.VelocitySupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/**
 * <p>Adapted from <a href="https://github.com/VelocityPowered/CrossStitch">CrossStitch</a>'s patch.</p>
 *
 * @see <a href="https://github.com/VelocityPowered/CrossStitch/blob/master/src/main/java/com/velocitypowered/crossstitch/mixin/command/CommandTreeSerializationMixin.java">CommandTreeSerializationMixin</a>
 */
@Mixin(targets = "net.minecraft.network.protocol.game.ClientboundCommandsPacket$ArgumentNodeStub")
public class WrapCommandSerializationMixin
{
	@Unique
	private static final Set<String> BUILT_IN_REGISTRY_KEYS = Set.of("minecraft", "brigadier");
	
	@Unique
	private static final int MOD_ARGUMENT_INDICATOR = -256;
	
	@Inject(
			method = "serializeCap(Lnet/minecraft/network/FriendlyByteBuf;Lnet/minecraft/commands/synchronization/ArgumentTypeInfo;Lnet/minecraft/commands/synchronization/ArgumentTypeInfo$Template;)V",
			at = @At("HEAD"),
			cancellable = true
	)
	private static <A extends ArgumentType<?>, T extends ArgumentTypeInfo.Template<A>> void serializeCap(
			FriendlyByteBuf output,
			ArgumentTypeInfo<A, T> info,
			ArgumentTypeInfo.Template<A> argumentType,
			CallbackInfo callback
	)
	{
		if(VelocitySupport.hasSecret())
		{
			var key = BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getKey(info);
			if(key == null || !BUILT_IN_REGISTRY_KEYS.contains(key.getNamespace()))
			{
				callback.cancel();
				
				output.writeVarInt(MOD_ARGUMENT_INDICATOR);
				output.writeVarInt(BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getId(info));
				
				var source = Unpooled.buffer();
				try
				{
					var extraData = output instanceof RegistryFriendlyByteBuf registryBuf ?
							new RegistryFriendlyByteBuf(source, registryBuf.registryAccess(), registryBuf.getConnectionType()) :
							new FriendlyByteBuf(source);
					info.serializeToNetwork((T) argumentType, extraData);
					
					output.writeVarInt(extraData.readableBytes());
					output.writeBytes(extraData);
				}
				finally
				{
					output.release();
				}
			}
		}
	}
}
