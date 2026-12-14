package com.commandpalette;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.UIManager;
import net.runelite.client.ui.ContainableFrame;

/**
 * RuneLite has no API for listing the side panels or opening another plugin's, so this works on the client
 * window's Swing components instead. The sidebar paints its tabs itself, in one component for those always on
 * screen and another for those in its overflow menu: the tabs are read from the tooltips and the picture of each,
 * and opened by giving the component the click it would get from the mouse.
 */
final class Sidebar
{
	// the client's classes aren't public, so they are known by name
	private static final String SIDEBAR_CLASS = "net.runelite.client.ui.Sidebar";
	private static final String TABS_CLASS = SIDEBAR_CLASS + "$TabButtonContainer";

	// the size of a tab and of the icon in the middle of it, as the client lays them out
	private static final int TAB_WIDTH = 31;
	private static final int TAB_HEIGHT = 26;
	private static final int ICON_SIZE = 16;

	// the title bar button that hides and shows the sidebar, as the client labels it in either state
	private static final String OPEN_SIDEBAR_TOOLTIP = "Open sidebar";
	private static final String CLOSE_SIDEBAR_TOOLTIP = "Close sidebar";

	/**
	 * A panel's tab, where it was when the tabs were listed.
	 */
	static final class Tab
	{
		private final JComponent container;
		private final int x;
		private final int y;
		private final String name;
		private final ImageIcon icon;
		private final boolean selected;

		private Tab(JComponent container, int x, int y, String name, ImageIcon icon, boolean selected)
		{
			this.container = container;
			this.x = x;
			this.y = y;
			this.name = name;
			this.icon = icon;
			this.selected = selected;
		}

		String getName()
		{
			return name;
		}

		ImageIcon getIcon()
		{
			return icon;
		}

		/**
		 * Whether this is the sidebar's current panel, which shows unless the sidebar is hidden.
		 */
		boolean isSelected()
		{
			return selected;
		}

		/**
		 * What clicking the tab does: opens its panel, or closes it if it is the one showing.
		 */
		void click()
		{
			final MouseEvent pressed = event(MouseEvent.MOUSE_PRESSED);
			final MouseEvent released = event(MouseEvent.MOUSE_RELEASED);
			final MouseEvent clicked = event(MouseEvent.MOUSE_CLICKED);
			for (MouseListener listener : container.getMouseListeners())
			{
				listener.mousePressed(pressed);
				listener.mouseReleased(released);
				listener.mouseClicked(clicked);
			}
		}

		private MouseEvent event(int id)
		{
			return mouseEvent(container, id, x, y, MouseEvent.BUTTON1);
		}
	}

	private Sidebar()
	{
	}

	static JFrame findClientFrame()
	{
		for (Window window : Window.getWindows())
		{
			if (window instanceof ContainableFrame)
			{
				return (JFrame) window;
			}
		}
		return null;
	}

	/**
	 * The sidebar within the client window, or null.
	 */
	static Container find(Container window)
	{
		return (Container) search(window, c -> SIDEBAR_CLASS.equals(c.getClass().getName()));
	}

	/**
	 * The tabs in the sidebar, followed by those in its overflow menu.
	 */
	static List<Tab> tabs(Container window, Container sidebar)
	{
		final List<Tab> tabs = new ArrayList<>();
		final JComponent main = (JComponent) search(sidebar, Sidebar::isTabs);
		if (main == null)
		{
			return tabs;
		}
		if (main.getHeight() == 0)
		{
			// Never laid out, as the client started with the sidebar hidden. The client sizes it again on showing it.
			main.setSize(TAB_WIDTH, Math.max(window.getHeight(), TAB_HEIGHT));
			main.setSize(main.getPreferredSize().width, main.getHeight());
		}
		read(main, tabs);

		// the overflow menu's contents are in a popup, which is only part of the window while it is open
		final JMenu overflow = (JMenu) search(main, c -> c instanceof JMenu);
		if (overflow != null)
		{
			for (Component component : overflow.getMenuComponents())
			{
				if (isTabs(component))
				{
					if (!component.isShowing())
					{
						component.setSize(component.getPreferredSize());
					}
					read((JComponent) component, tabs);
				}
			}
		}
		return tabs;
	}

	private static boolean isTabs(Component component)
	{
		return component instanceof JComponent && TABS_CLASS.equals(component.getClass().getName());
	}

	// The tabs are on a grid, filled a column at a time
	private static void read(JComponent container, List<Tab> out)
	{
		if (container.getWidth() <= 0 || container.getHeight() <= 0)
		{
			return;
		}
		// places the tabs, in case any were added or moved since it was last on screen
		container.doLayout();

		final BufferedImage picture = new BufferedImage(container.getWidth(), container.getHeight(),
			BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = picture.createGraphics();
		container.print(g);
		g.dispose();

		for (int x = 0; x + TAB_WIDTH <= container.getWidth(); x += TAB_WIDTH)
		{
			for (int y = 0; y + TAB_HEIGHT <= container.getHeight(); y += TAB_HEIGHT)
			{
				final int middleX = x + TAB_WIDTH / 2;
				final int middleY = y + TAB_HEIGHT / 2;
				final String tooltip = container.getToolTipText(
					mouseEvent(container, MouseEvent.MOUSE_MOVED, middleX, middleY, MouseEvent.NOBUTTON));
				if (tooltip != null)
				{
					final String name = tooltip.isEmpty() ? "Panel " + (out.size() + 1) : tooltip;
					final BufferedImage tab = picture.getSubimage(x, y, TAB_WIDTH, TAB_HEIGHT);
					out.add(new Tab(container, middleX, middleY, name, icon(tab), isSelected(tab)));
				}
			}
		}
	}

	// The selected tab has a bar down the side, which side depending on that of the window the sidebar is on
	private static boolean isSelected(BufferedImage tab)
	{
		final Color bar = UIManager.getColor("TabbedPane.underlineColor");
		return bar != null
			&& (tab.getRGB(1, 1) == bar.getRGB() || tab.getRGB(TAB_WIDTH - 2, 1) == bar.getRGB());
	}

	// the middle of the tab, without the background
	private static ImageIcon icon(BufferedImage tab)
	{
		final int left = (TAB_WIDTH - ICON_SIZE) / 2;
		final int top = (TAB_HEIGHT - ICON_SIZE) / 2;
		final int background = tab.getRGB(left - 1, top - 1);
		final BufferedImage icon = new BufferedImage(ICON_SIZE, ICON_SIZE, BufferedImage.TYPE_INT_ARGB);
		for (int x = 0; x < ICON_SIZE; x++)
		{
			for (int y = 0; y < ICON_SIZE; y++)
			{
				final int rgb = tab.getRGB(left + x, top + y);
				if (rgb != background)
				{
					icon.setRGB(x, y, rgb);
				}
			}
		}
		return new ImageIcon(icon);
	}

	private static MouseEvent mouseEvent(Component source, int id, int x, int y, int button)
	{
		// with the position on screen given, as the sidebar may not be on it to work that out from
		return new MouseEvent(source, id, System.currentTimeMillis(), 0, x, y, x, y, 1, false, button);
	}

	/**
	 * The client's own button for hiding or showing the sidebar, or null: it only exists with the custom title bar.
	 */
	static JButton toggleButton(Container window, Container sidebar)
	{
		final String tooltip = sidebar.isVisible() ? CLOSE_SIDEBAR_TOOLTIP : OPEN_SIDEBAR_TOOLTIP;
		return (JButton) search(window, c -> c instanceof JButton && tooltip.equals(((JButton) c).getToolTipText()));
	}

	// breadth first, so the outermost match wins
	private static Component search(Container root, Predicate<Component> test)
	{
		final Deque<Component> queue = new ArrayDeque<>();
		queue.add(root);
		while (!queue.isEmpty())
		{
			final Component component = queue.poll();
			if (test.test(component))
			{
				return component;
			}
			if (component instanceof Container)
			{
				for (Component child : ((Container) component).getComponents())
				{
					queue.add(child);
				}
			}
		}
		return null;
	}
}
