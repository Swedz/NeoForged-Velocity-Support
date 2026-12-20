package net.swedz.velocitysupport;

import net.minecraft.server.dedicated.DedicatedServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

@Mod(
		value = VelocitySupport.ID,
		dist = Dist.DEDICATED_SERVER
)
public final class VelocitySupport
{
	public static final String ID   = "velocity_support";
	public static final String NAME = "Velocity Support";
	
	public static final Logger LOGGER = LoggerFactory.getLogger(NAME);
	
	private static volatile boolean       enabled;
	private static volatile SecretKeySpec secretKey;
	
	public VelocitySupport()
	{
		NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, (event) ->
		{
			if(event.getServer() instanceof DedicatedServer server)
			{
				if(server.getProperties().onlineMode)
				{
					enabled = false;
					secretKey = null;
					LOGGER.warn("Server loaded in online mode! Your proxy will be unable to connect to this server like this. Set online-mode=false in your server.properties file.");
				}
				else
				{
					enabled = true;
					setup();
				}
			}
			else
			{
				enabled = false;
				secretKey = null;
				LOGGER.warn("Loaded on a non-dedicated server... why!? This will do nothing for you.");
			}
		});
	}
	
	private static void setup()
	{
		try
		{
			secretKey = loadSecretKey();
			LOGGER.info("Successfully read secret key from forwarding.secret!");
		}
		catch (Exception ex)
		{
			secretKey = null;
			LOGGER.error("Failed to read secret key from file forwarding.secret. Rejecting all logins until a valid forwarding.secret is configured.", ex);
		}
	}
	
	private static SecretKeySpec loadSecretKey() throws IOException
	{
		var path = FMLPaths.GAMEDIR.get()
				.resolve("forwarding.secret");
		if(!Files.exists(path))
		{
			throw new IllegalStateException("Unable to find secret key file");
		}
		var content = Files.readString(path, StandardCharsets.UTF_8).trim();
		if(content.isEmpty())
		{
			throw new IllegalStateException("Secret key file is empty");
		}
		return new SecretKeySpec(content.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
	}
	
	public static boolean isEnabled()
	{
		return enabled;
	}
	
	public static boolean hasSecret()
	{
		return secretKey != null;
	}
	
	public static SecretKeySpec secret()
	{
		return secretKey;
	}
}