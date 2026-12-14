package com.commandpalette;

import com.google.inject.Guice;
import com.google.inject.Injector;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import net.runelite.api.Client;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.laf.RuneLiteLAF;
import org.junit.After;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Against the client's real sidebar, so that an update which changes how it works shows up here.
 */
public class SidebarCommandsTest
{
	private final List<String> events = new ArrayList<>();
	private LookAndFeel previousLaf;
	private ConfigManager configManager;
	private ClientToolbar toolbar;
	private SidebarCommands source;
	private JPanel window;
	private JPanel titleBar;
	private JComponent sidebar;
	private NavigationButton config;
	private NavigationButton loot;

	private class Panel extends PluginPanel
	{
		private final String name;

		private Panel(String name)
		{
			this.name = name;
		}

		@Override
		public void onActivate()
		{
			events.add("+" + name);
		}

		@Override
		public void onDeactivate()
		{
			events.add("-" + name);
		}
	}

	@Before
	public void buildWindow() throws Exception
	{
		previousLaf = UIManager.getLookAndFeel();
		SwingUtilities.invokeAndWait(RuneLiteLAF::setup);
		configManager = mock(ConfigManager.class);
		build();
	}

	@After
	public void resetLookAndFeel() throws Exception
	{
		UIManager.setLookAndFeel(previousLaf);
	}

	private void build() throws Exception
	{
		final Injector injector = Guice.createInjector(binder ->
		{
			binder.bind(Client.class).toInstance(mock(Client.class));
			binder.bind(RuneLiteConfig.class).toInstance(mock(RuneLiteConfig.class));
			binder.bind(ConfigManager.class).toInstance(configManager);
		});
		toolbar = injector.getInstance(ClientToolbar.class);
		sidebar = (JComponent) injector.getInstance(Class.forName("net.runelite.client.ui.Sidebar"));
		source = new SidebarCommands(toolbar);

		titleBar = new JPanel();
		window = new JPanel(new BorderLayout());
		window.add(titleBar, BorderLayout.NORTH);
		window.add(sidebar, BorderLayout.EAST);
		window.setSize(800, 600);

		config = button("config", "Configuration", 0);
		loot = button("loot", "Loot Tracker", 1);
		toolbar.addNavigation(config);
		toolbar.addNavigation(loot);
		toolbar.addNavigation(button("unnamed", "", 2));
		layOut();
	}

	private NavigationButton button(String id, String tooltip, int priority)
	{
		final BufferedImage icon = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = icon.createGraphics();
		g.setColor(new Color(200, 5 * priority, 0));
		g.fillRect(4, 4, 8, 8);
		g.dispose();
		return NavigationButton.builder().id(id).tooltip(tooltip).icon(icon).priority(priority)
			.panel(new Panel(tooltip)).build();
	}

	private void layOut() throws Exception
	{
		// the toolbar adds and removes on the Swing thread
		SwingUtilities.invokeAndWait(() ->
		{
			window.doLayout();
			sidebar.doLayout();
		});
	}

	private List<Command> commands() throws Exception
	{
		final List<Command> commands = new ArrayList<>();
		SwingUtilities.invokeAndWait(() -> source.collect(window, commands));
		return commands;
	}

	private void run(Command command) throws Exception
	{
		SwingUtilities.invokeAndWait(command::run);
	}

	private List<String> describe() throws Exception
	{
		return commands().stream().map(c -> c.getTitle() + " / " + c.getDetail()).collect(Collectors.toList());
	}

	@Test
	public void listsEveryPanelInSidebarOrder() throws Exception
	{
		assertEquals(List.of("Configuration / Open panel", "Loot Tracker / Open panel", "Panel 3 / Open panel"), describe());
	}

	@Test
	public void takesTheIconsWithoutTheirBackground() throws Exception
	{
		final BufferedImage icon = (BufferedImage) ((ImageIcon) commands().get(1).getIcon()).getImage();
		assertEquals(0, icon.getRGB(0, 0));
		assertEquals(new Color(200, 5, 0).getRGB(), icon.getRGB(8, 8));
	}

	@Test
	public void opensAPanelAndOffersToCloseIt() throws Exception
	{
		run(commands().get(1));
		assertEquals(List.of("+Loot Tracker"), events);
		assertEquals(List.of("Configuration / Open panel", "Loot Tracker / Open panel (showing)", "Panel 3 / Open panel",
			"Close side panel / "), describe());

		run(commands().get(3));
		assertEquals(List.of("+Loot Tracker", "-Loot Tracker"), events);
		assertEquals(3, commands().size());
	}

	@Test
	public void switchesFromOnePanelToAnother() throws Exception
	{
		run(commands().get(1));
		run(commands().get(0));
		assertEquals(List.of("+Loot Tracker", "-Loot Tracker", "+Configuration"), events);
	}

	@Test
	public void leavesThePanelThatIsShowingOpen() throws Exception
	{
		run(commands().get(1));
		run(commands().get(1));
		assertEquals(List.of("+Loot Tracker"), events);
	}

	@Test
	public void followsAPanelThatMovedSinceTheCommandsWereListed() throws Exception
	{
		final Command command = commands().get(1);
		toolbar.removeNavigation(config);
		layOut();
		run(command);
		assertEquals(List.of("+Loot Tracker"), events);
	}

	@Test
	public void doesNothingForAPanelThatIsGone() throws Exception
	{
		final Command command = commands().get(1);
		toolbar.removeNavigation(loot);
		layOut();
		run(command);
		assertTrue(events.isEmpty());
	}

	@Test
	public void showsAHiddenSidebar() throws Exception
	{
		// selected before it was hidden, so that a click alone would close it
		run(commands().get(1));
		events.clear();
		sidebar.setVisible(false);
		assertEquals(List.of("Configuration / Open panel", "Loot Tracker / Open panel", "Panel 3 / Open panel"), describe());

		run(commands().get(1));
		assertTrue(sidebar.isVisible());
		assertEquals(List.of("+Loot Tracker"), events);
	}

	@Test
	public void listsTheTabsOfASidebarHiddenFromTheStart() throws Exception
	{
		window.remove(sidebar);
		sidebar.getComponent(0).setSize(0, 0);
		sidebar.setVisible(false);
		window.add(sidebar, BorderLayout.EAST);

		assertEquals(3, commands().size());
		run(commands().get(0));
		assertTrue(sidebar.isVisible());
		assertEquals(List.of("+Configuration"), events);
	}

	@Test
	public void opensPanelsInTheOverflowMenu() throws Exception
	{
		when(configManager.getConfiguration(RuneLiteConfig.GROUP_NAME, "sidebarOrder"))
			.thenReturn("config 0,>,loot 1,unnamed 2");
		build();
		assertEquals(List.of("Configuration / Open panel", "Loot Tracker / Open panel", "Panel 3 / Open panel"), describe());

		run(commands().get(1));
		assertEquals(List.of("+Loot Tracker"), events);
		assertEquals("Open panel (showing)", commands().get(1).getDetail());
	}

	@Test
	public void listsTabsInMoreThanOneColumn() throws Exception
	{
		for (int i = 3; i < 40; i++)
		{
			toolbar.addNavigation(button("extra" + i, "Extra " + i, i));
		}
		layOut();
		assertEquals(40, commands().size());
		run(commands().get(39));
		assertEquals(1, events.size());
		assertTrue(events.get(0).startsWith("+Extra "));
	}

	@Test
	public void offersTheClientsButtonForHidingTheSidebar() throws Exception
	{
		final JButton button = new JButton();
		button.setToolTipText("Close sidebar");
		button.addActionListener(e -> sidebar.setVisible(false));
		titleBar.add(button);

		final Command hide = commands().get(3);
		assertEquals("Hide sidebar", hide.getTitle());
		run(hide);
		assertFalse(sidebar.isVisible());
	}
}
