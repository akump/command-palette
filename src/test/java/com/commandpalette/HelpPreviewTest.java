package com.commandpalette;

import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JWindow;
import net.runelite.client.config.Keybind;
import net.runelite.client.ui.laf.RuneLiteLAF;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Assume;
import org.junit.Test;

public class HelpPreviewTest
{
	private static HelpCommand help(boolean timers)
	{
		return new HelpCommand(config(timers));
	}

	private static CommandPaletteConfig config(boolean timers)
	{
		return new CommandPaletteConfig()
		{
			@Override
			public Keybind hotkey()
			{
				return new Keybind(KeyEvent.VK_P, 0);
			}

			@Override
			public boolean timerCommands()
			{
				return timers;
			}
		};
	}

	@Test
	public void listsOnlyTheGroupsThatAreOn()
	{
		assertTrue(help(true).text().contains("timer 5m herb run"));
		assertFalse(help(false).text().contains("timer 5m herb run"));
	}

	/**
	 * Renders the help text to build/help.png.
	 */
	@Test
	public void renderPreview() throws Exception
	{
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		RuneLiteLAF.setup();

		final JLabel label = new JLabel(help(true).text());
		label.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		label.setOpaque(true);
		final JWindow window = new JWindow();
		window.setContentPane(label);
		window.pack();
		final BufferedImage image = new BufferedImage(label.getWidth(), label.getHeight(), BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		label.paint(g);
		g.dispose();
		window.dispose();

		final File out = new File("build/help.png");
		out.getParentFile().mkdirs();
		ImageIO.write(image, "png", out);
	}
}
