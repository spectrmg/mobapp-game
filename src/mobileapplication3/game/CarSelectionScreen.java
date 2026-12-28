// SPDX-License-Identifier: GPL-3.0-or-later

package mobileapplication3.game;

import mobileapplication3.platform.ui.RootContainer;

/** Vehicle picker shown from the main menu. */
public class CarSelectionScreen extends GenericMenu {
    private final String[] options = {
            "",
            "Standard car",
            "Rocket car",
            "Hover car",
            "Back",
            ""
    };

    public CarSelectionScreen() {
        loadParams(options, GameplayCanvas.isHoverCarSelected() ? 3 : (GameplayCanvas.isRocketCarSelected() ? 2 : 1));
        setFirstReachable(1);
        setLastReachable(4);
    }

    void selectPressed() {
        if (selected == 1) {
            GameplayCanvas.setRocketCarSelected(false);
            GameplayCanvas.setHoverCarSelected(false);
        } else if (selected == 2) {
            GameplayCanvas.setRocketCarSelected(true);
            GameplayCanvas.setHoverCarSelected(false);
        } else if (selected == 3) {
            GameplayCanvas.setHoverCarSelected(true);
            GameplayCanvas.setRocketCarSelected(false);
        }
        RootContainer.setRootUIComponent(new MenuCanvas());
    }
}
