package com.commandpalette;

import java.awt.Container;
import java.util.List;
import javax.inject.Inject;
import javax.swing.JButton;
import net.runelite.client.ui.ClientToolbar;

/**
 * A command per side panel, plus ones to close the open panel and to hide or show the whole sidebar.
 */
class SidebarCommands
{
	static final String PANEL_KIND = "panel:";
	static final String SIDEBAR_KIND = "sidebar:";
	static final String OPEN_DETAIL = "Open panel";
	static final String SHOWING_DETAIL = "Open panel (showing)";

	private final ClientToolbar clientToolbar;

	@Inject
	SidebarCommands(ClientToolbar clientToolbar)
	{
		this.clientToolbar = clientToolbar;
	}

	void collect(Container window, List<Command> out)
	{
		final Container sidebar = Sidebar.find(window);
		if (sidebar == null)
		{
			return;
		}

		boolean showing = false;
		for (Sidebar.Tab tab : Sidebar.tabs(window, sidebar))
		{
			final String name = tab.getName();
			final boolean current = sidebar.isVisible() && tab.isSelected();
			showing |= current;
			out.add(new Command(PANEL_KIND + name, name, current ? SHOWING_DETAIL : OPEN_DETAIL, tab.getIcon(),
				() -> open(window, name)));
		}
		if (showing)
		{
			out.add(new Command(SIDEBAR_KIND + "close", "Close side panel", "", Icons.CLOSE, this::closePanel));
		}

		final JButton toggle = Sidebar.toggleButton(window, sidebar);
		if (toggle != null)
		{
			out.add(new Command(SIDEBAR_KIND + "toggle", sidebar.isVisible() ? "Hide sidebar" : "Show sidebar", "", Icons.SIDEBAR, () -> toggle.doClick(0)));
		}
	}

	// Shows the sidebar with no panel open, whether or not it was hidden
	private void closePanel()
	{
		clientToolbar.openPanel(null);
	}

	/**
	 * Opens the side panel of that name, if there is one, showing the sidebar if it is hidden.
	 */
	private void open(Container window, String name)
	{
		final Container sidebar = Sidebar.find(window);
		if (sidebar == null)
		{
			return;
		}
		// listed again, as the tabs may have moved since the command was made
		for (Sidebar.Tab tab : Sidebar.tabs(window, sidebar))
		{
			if (!name.equals(tab.getName()))
			{
				continue;
			}
			if (!sidebar.isVisible())
			{
				// clicking the tab that was selected when the sidebar was hidden would close its panel
				closePanel();
				tab.click();
			}
			else if (!tab.isSelected())
			{
				tab.click();
			}
			return;
		}
	}
}
