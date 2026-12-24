package com.veloster.dashboard.vehicle;

/** Owns one receiver path at a time. Called on the main thread. */
public final class VehicleSource {
    public interface Client {
        void start(int transmission);
        void stop();
        void transmissionChanged(int transmission);
        /** False while calls started before stop() are still inside a vehicle service. */
        boolean stopped();
    }

    /** Stopped clients with calls still running; shared because a new Activity gets a new VehicleSource. */
    private static final java.util.List<Client> DRAINING = new java.util.ArrayList<Client>();

    /** True when no earlier client has a vehicle call running. Never blocks. */
    public static boolean drained() {
        for (java.util.Iterator<Client> each = DRAINING.iterator(); each.hasNext();)
            if (each.next().stopped()) each.remove();
        return DRAINING.isEmpty();
    }

    private Client active;

    public void start(Client client, int transmission) {
        stop();
        active = client;
        client.start(transmission);
    }

    public void stop() {
        if (active == null) return;
        Client old = active;
        active = null;
        try { old.stop(); }
        finally { if (!old.stopped()) DRAINING.add(old); }
    }

    public void transmissionChanged(int transmission) {
        if (active != null) active.transmissionChanged(transmission);
    }
}
