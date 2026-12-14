package me.vekster.lightanticheat.check;

public enum CheckName {
    FLIGHT_A(CheckType.MOVEMENT, "Flight_A", "Acceleration"),
    FLIGHT_B(CheckType.MOVEMENT, "Flight_B", "Height"),
    FLIGHT_C(CheckType.MOVEMENT, "Flight_C", "Trajectory/AirJump"),
    SPEED_A(CheckType.MOVEMENT, "Speed_A", "Horizontal"),
    SPEED_B(CheckType.MOVEMENT, "Speed_B", "Ground"),
    SPEED_C(CheckType.MOVEMENT, "Speed_C", "Prediction"),
    SPEED_D(CheckType.MOVEMENT, "Speed_D", "Liquid"),
    SPEED_E(CheckType.MOVEMENT, "Speed_E", "Limiter"),
    SPEED_F(CheckType.MOVEMENT, "Speed_F", "Legal Flight"),
    NOFALL_A(CheckType.MOVEMENT, "NoFall_A", "FallDistance Spoof"),
    NOFALL_B(CheckType.MOVEMENT, "NoFall_B", "Ground Spoof"),
    JUMP_A(CheckType.MOVEMENT, "Jump_A", "Vertical Speed"),
    JUMP_B(CheckType.MOVEMENT, "Jump_B", "Height"),
    LIQUIDWALK_A(CheckType.MOVEMENT, "LiquidWalk_A", "Jesus"),
    NOWEB_A(CheckType.MOVEMENT, "NoWeb_A", "Speed"),
    STEP_A(CheckType.MOVEMENT, "Step_A", "Descend - ReverseStep"),
    STEP_B(CheckType.MOVEMENT, "Step_B", "Ascend - Step"),
    VEHICLE_A(CheckType.MOVEMENT, "Vehicle_A", "BoatFly/EntityFly"),
    ELYTRA_A(CheckType.MOVEMENT, "Elytra_A", "Speed"),
    ELYTRA_B(CheckType.MOVEMENT, "Elytra_B", "Acceleration"),
    ELYTRA_C(CheckType.MOVEMENT, "Elytra_C", "Takeoff"),
    TRIDENT_A(CheckType.MOVEMENT, "Trident_A", "Speed"),
    KILLAURA_A(CheckType.COMBAT, "KillAura_A", "Snap/AimBot"),
    KILLAURA_B(CheckType.COMBAT, "KillAura_B", "HitBox"),
    KILLAURA_C(CheckType.COMBAT, "KillAura_C", "Raytrace"),
    KILLAURA_D(CheckType.COMBAT, "KillAura_D", "MultiAction"),
    REACH_A(CheckType.COMBAT, "Reach_A", "Horizontal"),
    REACH_B(CheckType.COMBAT, "Reach_B", "Vector"),
    CRITICALS_A(CheckType.COMBAT, "Criticals_A", "Packet"),
    CRITICALS_B(CheckType.COMBAT, "Criticals_B", "MiniJump"),
    AUTOCLICKER_A(CheckType.COMBAT, "AutoClicker_A", "Pattern"),
    AUTOCLICKER_B(CheckType.COMBAT, "AutoClicker_B", "Limit/Max CPS"),
    VELOCITY_A(CheckType.COMBAT, "Velocity_A", "AntiKnockback"),
    AIRPLACE_A(CheckType.INTERACTION, "AirPlace_A", "Air/LiquidPlace"),
    FASTPLACE_A(CheckType.INTERACTION, "FastPlace_A", "NoPlaceDelay"),
    BLOCKPLACE_A(CheckType.INTERACTION, "BlockPlace_A", "Rotation"),
    BLOCKPLACE_B(CheckType.INTERACTION, "BlockPlace_B", "Distance"),
    GHOSTBREAK_A(CheckType.INTERACTION, "GhostBreak_A", "BlockFace"),
    FASTBREAK_A(CheckType.INTERACTION, "FastBreak_A", "Speed"),
    BLOCKBREAK_A(CheckType.INTERACTION, "BlockBreak_A", "Rotation"),
    BLOCKBREAK_B(CheckType.INTERACTION, "BlockBreak_B", "Distance"),
    SCAFFOLD_A(CheckType.INTERACTION, "Scaffold_A", "Angle"),
    SCAFFOLD_B(CheckType.INTERACTION, "Scaffold_B", "Sprint"),
    MOREPACKETS_A(CheckType.PACKET, "MorePackets_A", "PacketRate"),
    MOREPACKETS_B(CheckType.PACKET, "MorePackets_B", "Nuker"),
    TIMER_A(CheckType.PACKET, "Timer_A", "Balance"),
    BADPACKETS_A(CheckType.PACKET, "BadPackets_A", "SelfInteract"),
    BADPACKETS_B(CheckType.PACKET, "BadPackets_B", "Invalid"),
    BADPACKETS_C(CheckType.PACKET, "BadPackets_C", "InvalidSlot"),
    SORTING_A(CheckType.INVENTORY, "Sorting_A", "InstantItemSorting"),
    ITEMSWAP_A(CheckType.INVENTORY, "ItemSwap_A", "InventoryWalk"),
    AUTOBOT_A(CheckType.PLAYER, "AutoBot_A", "AntiAFK"),
    SKINBLINKER_A(CheckType.PLAYER, "SkinBlinker_A", "PacketRate");

    public enum CheckType {
        MOVEMENT,
        COMBAT,
        INTERACTION,
        PACKET,
        INVENTORY,
        PLAYER
    }

    public final CheckType type;
    public final String title;
    public final String description;
    public final String group;
    public final Character check;

    CheckName(CheckType type, String title, String description) {
        this.type = type;
        this.title = title.replace("_", "");
        this.description = description;
        this.group = title.split("_", 2)[0];
        this.check = title.split("_", 2)[1].charAt(0);
    }
}

