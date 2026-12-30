package de.melanx.skyguis.util;

import ru.spark108.skyblock.data.Team;
import de.melanx.skyguis.SkyGUIs;

public class ToggleButtons {

    public static void toggleState(Team team, Type type) {
        switch (type) {
            case VISITS -> team.setAllowVisit(!team.allowsVisits());
            case JOIN_REQUEST -> team.setAllowJoinRequest(!team.allowsJoinRequests());
        }
        SkyGUIs.getNetwork().toggleState(team, type);
    }

    public enum Type {
        VISITS,
        JOIN_REQUEST
    }
}
