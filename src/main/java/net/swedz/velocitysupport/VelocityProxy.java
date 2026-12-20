package net.swedz.velocitysupport;

import com.google.common.net.InetAddresses;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;

import javax.crypto.Mac;
import java.net.InetAddress;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * <p>Adapted from <a href="https://github.com/PaperMC/Paper">Paper</a>'s class of the same name.</p>
 *
 * @see <a href="https://github.com/PaperMC/Paper/blob/main/paper-server/src/main/java/com/destroystokyo/paper/proxy/VelocityProxy.java">VelocityProxy</a>
 */
public final class VelocityProxy
{
	public static final int        MODERN_LAZY_SESSION              = 4;
	public static final byte       MAX_SUPPORTED_FORWARDING_VERSION = MODERN_LAZY_SESSION;
	public static final Identifier PLAYER_INFO_CHANNEL              = Identifier.fromNamespaceAndPath("velocity", "player_info");
	
	public static boolean checkIntegrity(FriendlyByteBuf buffer)
	{
		if(buffer.readableBytes() < 32)
		{
			return false;
		}
		
		byte[] signature = new byte[32];
		buffer.readBytes(signature);
		
		try
		{
			var mac = Mac.getInstance("HmacSHA256");
			mac.init(VelocitySupport.secret());
			for(var nioBuffer : buffer.nioBuffers())
			{
				mac.update(nioBuffer);
			}
			byte[] mySignature = mac.doFinal();
			return MessageDigest.isEqual(signature, mySignature);
		}
		catch (InvalidKeyException | NoSuchAlgorithmException e)
		{
			throw new AssertionError(e);
		}
	}
	
	public static InetAddress readAddress(FriendlyByteBuf buffer)
	{
		return InetAddresses.forString(buffer.readUtf(Short.MAX_VALUE));
	}
	
	public static GameProfile createProfile(FriendlyByteBuf buffer)
	{
		return ByteBufCodecs.GAME_PROFILE.decode(buffer);
	}
}