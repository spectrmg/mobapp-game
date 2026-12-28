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
            "Rally car",
            "Back",
            ""
    };

    public CarSelectionScreen() {
        loadParams(options, GameplayCanvas.isRallyCarSelected() ? 4 :
                (GameplayCanvas.isHoverCarSelected() ? 3 : (GameplayCanvas.isRocketCarSelected() ? 2 : 1)));
        setFirstReachable(1);
        setLastReachable(5);
    }

    void selectPressed() {
        if (selected >= 1 && selected <= 3) GameplayCanvas.setRallyCarSelected(false);
        if (selected == 1) {
            GameplayCanvas.setRocketCarSelected(false);
            GameplayCanvas.setHoverCarSelected(false);
        } else if (selected == 2) {
            GameplayCanvas.setRocketCarSelected(true);
            GameplayCanvas.setHoverCarSelected(false);
        } else if (selected == 4) {
            GameplayCanvas.setRallyCarSelected(true);
        } else if (selected == 3) {
            GameplayCanvas.setHoverCarSelected(true);
            GameplayCanvas.setRocketCarSelected(false);
        }
        RootContainer.setRootUIComponent(new MenuCanvas());
    }
}
