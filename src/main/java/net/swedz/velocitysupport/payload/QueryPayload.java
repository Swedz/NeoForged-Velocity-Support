package net.swedz.velocitysupport.payload;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.login.custom.CustomQueryPayload;
import net.minecraft.resources.Identifier;
import net.swedz.velocitysupport.VelocityProxy;

public record QueryPayload(
		Identifier id,
		byte version
) implements CustomQueryPayload
{
	public static final QueryPayload VELOCITY_PLAYER_INFO = new QueryPayload(
			VelocityProxy.PLAYER_INFO_CHANNEL,
			VelocityProxy.MAX_SUPPORTED_FORWARDING_VERSION
	);
	
	@Override
	public void write(FriendlyByteBuf buffer)
	{
		buffer.writeByte(version);
	}
}