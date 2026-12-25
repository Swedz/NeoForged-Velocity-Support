package net.swedz.velocitysupport.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.arguments.SerializableArgumentTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.swedz.velocitysupport.VelocitySupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

@Mixin(SerializableArgumentTypes.class)
public class WrapCommandSerializationMixin
{
	@Unique
	private static final Set<String> BUILT_IN_REGISTRY_KEYS = Set.of("minecraft", "brigadier");
	
	@Unique
	private static final int MOD_ARGUMENT_INDICATOR = -256;
	
	@ModifyExpressionValue(
			method = "<clinit>",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/network/codec/StreamCodec;dispatch(Ljava/util/function/Function;Ljava/util/function/Function;)Lnet/minecraft/network/codec/StreamCodec;"
			)
	)
	private static StreamCodec<RegistryFriendlyByteBuf, SerializableArgument<?>> wrapStreamCodec(
			StreamCodec<RegistryFriendlyByteBuf, SerializableArgument<?>> original
	)
	{
		return StreamCodec.of(
				(output, argument) ->
						encode(original, output, argument),
				original
		);
	}
	
	@Unique
	private static <T> void encode(
			StreamCodec<RegistryFriendlyByteBuf, SerializableArgument<?>> original,
			RegistryFriendlyByteBuf output,
			SerializableArgument<T> argument
	)
	{
		if(VelocitySupport.hasSecret())
		{
			var type = (SerializableArgument.Type<SerializableArgument<T>>) argument.type();
			var key = BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getKey(type);
			if(key == null || !BUILT_IN_REGISTRY_KEYS.contains(key.getNamespace()))
			{
				output.writeVarInt(MOD_ARGUMENT_INDICATOR);
				output.writeVarInt(BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getId(type));
				
				var source = Unpooled.buffer();
				var extraData = new RegistryFriendlyByteBuf(
						source,
						output.registries(),
						output.ids(),
						output.getConnectionType()
				);
				try
				{
					type.streamCodec().encode(extraData, argument);
					
					output.writeVarInt(extraData.readableBytes());
					output.writeBytes(extraData);
				}
				finally
				{
					extraData.release();
				}
				
				return;
			}
		}
		original.encode(output, argument);
	}
}
