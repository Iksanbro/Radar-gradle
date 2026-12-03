package dev.aeroschematics.gametest;

import ace.flight.block.FlightControlComputerBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

final class FcDiagnostics {
    private FcDiagnostics() {
    }

    static String describe(ServerLevel level, FcShip ship, ServerSubLevel in) {
        StringBuilder out = new StringBuilder();
        if (level.getBlockEntity(ship.in(in, "computer")) instanceof FlightControlComputerBlockEntity computer) {
            out.append("fcc[working=").append(computer.working).append(", thrusters=").append(computer.linkedThrusters.size())
                    .append(", controllers=").append(computer.getLinkedControllerEntriesSnapshot().size()).append(", speed=").append(computer.getSpeed()).append("] ");
        }
        if (level.getBlockEntity(ship.in(in, "computer")) instanceof FlightControlComputerBlockEntity computer) {
            out.append("fccTarget[F=").append(Double.longBitsToDouble(computer.workTargetFX)).append(',').append(Double.longBitsToDouble(computer.workTargetFY))
                    .append(',').append(Double.longBitsToDouble(computer.workTargetFZ)).append("] ");
        }
        for (String name : FcShip.THRUSTERS) {
            if (level.getBlockEntity(ship.in(in, name)) instanceof ace.flight.block.SmartVectorThrusterBlockEntity t) {
                double[] f = t.allocatedForce;
                out.append(name).append("[prop=").append(t.hasPropellantForThrust()).append(", nozzle=").append(t.hasNozzleForThrust())
                        .append(", max=").append(t.getEffectiveMaxThrustForComputer()).append(", alloc=").append(f == null ? "-" : java.util.Arrays.toString(f)).append("] ");
            }
        }
        if (level.getBlockEntity(ship.in(in, "altitude")) instanceof ace.flight.block.AltitudeHoldBlockEntity alt) {
            out.append("altBE[lastActive=").append(alt.lastActive).append(", contributing=").append(alt.isContributing()).append("] ");
        }
        out.append("mass=").append(in.getMassTracker().getMass()).append(' ');
        CompoundTag thruster = TestShip.saved(level, ship.in(in, "thruster_nw"));
        out.append("thruster[fuel=").append(thruster.getInt("fluidAmountMb")).append(", nozzle=").append(thruster.getBoolean("hasNozzle"))
                .append(", active=").append(thruster.getBoolean("active")).append(", enabled=").append(thruster.getBoolean("defaultEnabled"))
                .append(", oc=").append(thruster.getInt("ocx")).append(',').append(thruster.getInt("ocy")).append(',').append(thruster.getInt("ocz")).append("] ");
        CompoundTag altitude = TestShip.saved(level, ship.in(in, "altitude"));
        out.append("alt[active=").append(altitude.getBoolean("lastActive")).append(", working=").append(altitude.getBoolean("lastWorking"))
                .append(", mode=").append(altitude.getInt("altitudeMode")).append(", target=").append(altitude.getDouble("presetAltitude"))
                .append(", speed=").append(altitude.getFloat("Speed")).append("] ");
        if (level.getBlockEntity(ship.in(in, "terminal")) instanceof ace.flight.block.NavigationTerminalBlockEntity terminal) {
            out.append("terminal[").append(terminal.getEditorSnapshot()).append(", held=").append(terminal.getHeldItem().getItem()).append("] ");
        }
        CompoundTag velocity = TestShip.saved(level, ship.in(in, "velocity"));
        out.append("vel[active=").append(velocity.getBoolean("lastActive")).append(", nav=").append(velocity.getBoolean("lastNavigationTargetActive"))
                .append(", target=").append(velocity.getDouble("lastEffectiveTargetVy")).append(", vy=").append(velocity.getDouble("lastBodyVy")).append("] ");
        out.append("kin[");
        for (String part : java.util.List.of("motor_fcc", "shaft_fcc", "computer", "motor_vel", "shaft_vel", "velocity", "motor_alt", "altitude")) {
            if (level.getBlockEntity(ship.in(in, part)) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity kinetic) {
                out.append(part).append('=').append(kinetic.getSpeed()).append(kinetic.hasSource() ? "" : "(no source)").append(' ');
            } else {
                out.append(part).append("=- ");
            }
        }
        out.append("] ");
        int actors = 0;
        for (Object ignored : in.getPlot().getBlockEntityActors()) {
            actors++;
        }
        out.append("actors=").append(actors).append(" vel=").append(in.latestLinearVelocity)
                .append(" locked=").append(dev.simulated_team.simulated.content.physics_staff.PhysicsStaffServerHandler.get(level).isLocked(in)).append(' ');
        out.append("y=").append(in.logicalPose().position().y);
        return out.toString();
    }
}
