package net.swedz.velocitysupport.mixin;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import net.swedz.velocitysupport.VelocityProxy;
import net.swedz.velocitysupport.VelocitySupport;
import net.swedz.velocitysupport.payload.QueryAnswerPayload;
import net.swedz.velocitysupport.payload.QueryPayload;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.InetSocketAddress;
import java.util.concurrent.ThreadLocalRandom;

@Mixin(ServerLoginPacketListenerImpl.class)
public class ServerLoginPacketListenerImplMixin
{
	@Shadow
	@Final
	static Logger LOGGER;
	
	@Shadow
	@Final
	Connection connection;
	
	@Unique
	private int velocitySupport$loginMessageId;
	
	@Unique
	private boolean velocitySupport$awaitingQuery;
	
	@Shadow
	public void disconnect(Component reason)
	{
		throw new UnsupportedOperationException();
	}
	
	@Shadow
	public String getUserName()
	{
		throw new UnsupportedOperationException();
	}
	
	@Shadow
	private void startOfflineClientVerification(GameProfile profile)
	{
		throw new UnsupportedOperationException();
	}
	
	@Inject(
			method = "handleHello",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/server/network/ServerLoginPacketListenerImpl;startOfflineClientVerification(Lcom/mojang/authlib/GameProfile;)V",
					ordinal = 1
			),
			cancellable = true
	)
	private void velocitySupport$handleHello(ServerboundHelloPacket packet,
											 CallbackInfo callback)
	{
		if(!VelocitySupport.isEnabled())
		{
			return;
		}
		
		callback.cancel();
		
		if(!VelocitySupport.hasSecret())
		{
			this.disconnect(Component.literal("Proxy forwarding is not configured properly on this server."));
			return;
		}
		
		if(velocitySupport$awaitingQuery)
		{
			this.disconnect(Component.literal("Unexpected hello packet."));
			return;
		}
		
		velocitySupport$loginMessageId = ThreadLocalRandom.current().nextInt();
		velocitySupport$awaitingQuery = true;
		
		var queryPacket = new ClientboundCustomQueryPacket(
				velocitySupport$loginMessageId,
				QueryPayload.VELOCITY_PLAYER_INFO
		);
		connection.send(queryPacket);
	}
	
	@Inject(
			method = "handleCustomQueryPacket",
			at = @At("HEAD"),
			cancellable = true
	)
	private void velocitySupport$handleCustomQueryPacket(ServerboundCustomQueryAnswerPacket packet,
														 CallbackInfo callback)
	{
		var payload = packet.payload() instanceof QueryAnswerPayload answer ? answer : null;
		try
		{
			if(VelocitySupport.hasSecret() &&
			   velocitySupport$awaitingQuery &&
			   packet.transactionId() == velocitySupport$loginMessageId)
			{
				velocitySupport$awaitingQuery = false;
				callback.cancel();
				
				try
				{
					if(payload == null)
					{
						this.disconnect(Component.literal("You must connect through the server proxy."));
						return;
					}
					
					var buffer = payload.buffer();
					if(!VelocityProxy.checkIntegrity(buffer))
					{
						this.disconnect(Component.literal("Unable to verify player details."));
						return;
					}
					
					int version = buffer.readVarInt();
					if(version < 1 || version > VelocityProxy.MAX_SUPPORTED_FORWARDING_VERSION)
					{
						throw new IllegalStateException("Unsupported forwarding version " + version + ", expected between 1 and " + VelocityProxy.MAX_SUPPORTED_FORWARDING_VERSION);
					}
					
					var listening = connection.getRemoteAddress();
					int port = listening instanceof InetSocketAddress address ? address.getPort() : 0;
					connection.address = new InetSocketAddress(VelocityProxy.readAddress(buffer), port);
					var profile = VelocityProxy.createProfile(buffer);
					
					LOGGER.info("UUID of player {} is {}", profile.name(), profile.id());
					this.startOfflineClientVerification(profile);
				}
				catch (Exception ex)
				{
					this.disconnect(Component.literal("Failed to verify."));
					VelocitySupport.LOGGER.warn("Failed to verify {}", this.getUserName(), ex);
				}
			}
		}
		finally
		{
			if(payload != null)
			{
				payload.buffer().release();
			}
		}
	}
}