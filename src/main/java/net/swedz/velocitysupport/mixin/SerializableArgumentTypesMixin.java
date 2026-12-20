package net.swedz.velocitysupport.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.arguments.SerializableArgumentTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.swedz.velocitysupport.VelocitySupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * <p>Adapted from <a href="https://github.com/VelocityPowered/CrossStitch">CrossStitch</a>'s patch.</p>
 *
 * @see <a href="https://github.com/VelocityPowered/CrossStitch/blob/master/src/main/java/com/velocitypowered/crossstitch/mixin/command/CommandTreeSerializationMixin.java">CommandTreeSerializationMixin</a>
 */
@Mixin(SerializableArgumentTypes.class)
public class SerializableArgumentTypesMixin
{
	@Unique
	private static final int MOD_ARGUMENT_INDICATOR = -256;
	
	@ModifyExpressionValue(
			method = "<clinit>",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/network/codec/StreamCodec;dispatch(Ljava/util/function/Function;Ljava/util/function/Function;)Lnet/minecraft/network/codec/StreamCodec;"
			)
	)
	private static StreamCodec<RegistryFriendlyByteBuf, SerializableArgument<?>> velocitySupport$wrapStreamCodec(
			StreamCodec<RegistryFriendlyByteBuf, SerializableArgument<?>> original
	)
	{
		return StreamCodec.of(
				(buffer, argument) ->
				{
					if(VelocitySupport.hasSecret())
					{
						var type = argument.type();
						var key = BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getKey(type);
						if(key == null || !Identifier.DEFAULT_NAMESPACE.equals(key.getNamespace()))
						{
							velocitySupport$serializeModArgument(buffer, argument, type);
							return;
						}
					}
					original.encode(buffer, argument);
				},
				original::decode
		);
	}
	
	@SuppressWarnings("unchecked")
	@Unique
	private static <A extends SerializableArgument<?>> void velocitySupport$serializeModArgument(
			RegistryFriendlyByteBuf buffer,
			SerializableArgument<?> argument,
			SerializableArgument.Type<A> type
	)
	{
		buffer.writeVarInt(MOD_ARGUMENT_INDICATOR);
		buffer.writeVarInt(BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getIdOrThrow(type));
		
		var extraData = new RegistryFriendlyByteBuf(Unpooled.buffer(32), buffer.registries(), buffer.ids(), buffer.getConnectionType());
		try
		{
			type.streamCodec().encode(extraData, (A) argument);
			
			buffer.writeVarInt(extraData.readableBytes());
			buffer.writeBytes(extraData);
		}
		finally
		{
			extraData.release();
		}
	}
}