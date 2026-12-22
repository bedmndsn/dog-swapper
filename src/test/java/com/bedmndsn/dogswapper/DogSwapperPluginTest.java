package com.bedmndsn.dogswapper;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class DogSwapperPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(DogSwapperPlugin.class);
		RuneLite.main(args);
	}
}
