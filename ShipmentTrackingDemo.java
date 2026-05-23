import java.time.LocalDateTime;
import java.util.*;

enum ShipmentStatus {
    CREATED,
    PICKED_UP,
    IN_TRANSIT,
    ARRIVED_AT_HUB,
    OUT_FOR_DELIVERY,
    DELIVERED,
    FAILED,
    CANCELLED
}

class StatusChange {
    private ShipmentStatus oldStatus;
    private ShipmentStatus newStatus;
    private LocalDateTime timestamp;
    private String updatedBy;

    public StatusChange(ShipmentStatus oldStatus, ShipmentStatus newStatus,
                       LocalDateTime timestamp, String updatedBy) {
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.timestamp = timestamp;
        this.updatedBy = updatedBy;
    }

    public ShipmentStatus getOldStatus() { return oldStatus; }
    public ShipmentStatus getNewStatus() { return newStatus; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getUpdatedBy() { return updatedBy; }

    @Override
    public String toString() {
    String from = (oldStatus == null) ? "[INITIAL]" : oldStatus.toString();
    return String.format("%s -> %s at %s by %s",
        from, newStatus, timestamp, updatedBy);
    }   
}

class Shipment {
    private int resiNumber;
    private String destination;
    private ShipmentStatus currentStatus;
    private LocalDateTime createdAt;
    private List<StatusChange> history;
    private Stack<ShipmentStatus> statusStack;

    public Shipment(int resiNumber, String destination) {
        this.resiNumber = resiNumber;
        this.destination = destination;
        this.currentStatus = ShipmentStatus.CREATED;
        this.createdAt = LocalDateTime.now();
        this.history = new ArrayList<>();
        this.statusStack = new Stack<>();

        // Inisialisasi dengan status awal
        statusStack.push(ShipmentStatus.CREATED);
        history.add(new StatusChange(null, ShipmentStatus.CREATED,
                                     createdAt, "SYSTEM"));
    }

    // Getter dan setter
    public int getResiNumber() { return resiNumber; }
    public String getDestination() { return destination; }
    public ShipmentStatus getCurrentStatus() { return currentStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<StatusChange> getHistory() { return new ArrayList<>(history); }

    // Method untuk internal use oleh TrackingSystem
    void setCurrentStatus(ShipmentStatus status) { this.currentStatus = status; }
    void addToHistory(StatusChange change) { this.history.add(change); }
    Stack<ShipmentStatus> getStatusStack() { return statusStack; }

    @Override
    public String toString() {
        return String.format("Shipment[Resi: %d, Tujuan: %s, Status: %s]",
            resiNumber, destination, currentStatus);
    }
}

class TrackingSystem {
    private Queue<Shipment> processingQueue;
    private HashMap<Integer, Shipment> shipmentMap;
    private int processedCount;

    public TrackingSystem() {
        this.processingQueue = new LinkedList<>();
        this.shipmentMap = new HashMap<>();
        this.processedCount = 0;
    }

    // Method untuk menambahkan shipment baru
    public void addShipment(Shipment shipment) {
        shipmentMap.put(shipment.getResiNumber(), shipment);
        processingQueue.offer(shipment);
        System.out.println("Shipment baru ditambahkan: " + shipment);
    }

    // Update status dengan validasi
    public void updateStatus(int id, String status) {
        Shipment shipment = shipmentMap.get(id);
        if (shipment == null) {
            System.out.println("Shipment dengan resi " + id + " tidak ditemukan");
            return;
        }

        ShipmentStatus newStatus;
        try {
            newStatus = ShipmentStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            System.out.println("Status tidak valid: " + status);
            return;
        }

        if (!isValidTransition(shipment.getCurrentStatus(), newStatus)) {
            System.out.println("Transisi tidak valid: " +
                shipment.getCurrentStatus() + " -> " + newStatus);
            return;
        }

        // Record perubahan dalam history
        ShipmentStatus oldStatus = shipment.getCurrentStatus();
        StatusChange change = new StatusChange(oldStatus, newStatus,
                                              LocalDateTime.now(), "OPERATOR");
        shipment.addToHistory(change);
        shipment.getStatusStack().push(newStatus);
        shipment.setCurrentStatus(newStatus);

        System.out.println("Status updated: " + change);
    }

    // Rollback ke status sebelumnya
    public void rollbackStatus(int id) {
        Shipment shipment = shipmentMap.get(id);
        if (shipment == null) {
            System.out.println("Shipment tidak ditemukan");
            return;
        }

        Stack<ShipmentStatus> stack = shipment.getStatusStack();
        if (stack.size() <= 1) {
            System.out.println("Tidak dapat rollback status awal");
            return;
        }

        // Pop status sekarang, ambil status sebelumnya
        ShipmentStatus currentStatus = stack.pop();
        ShipmentStatus previousStatus = stack.peek();

        // Catat rollback dalam history
        StatusChange rollback = new StatusChange(currentStatus, previousStatus,
                                                 LocalDateTime.now(), "ROLLBACK");
        shipment.addToHistory(rollback);
        shipment.setCurrentStatus(previousStatus);

        System.out.println("Rollback berhasil: " + rollback);
    }

    // Process shipment berdasarkan urutan kedatangan
    public void processShipment() {
        if (processingQueue.isEmpty()) {
            System.out.println("Tidak ada shipment untuk diproses");
            return;
        }

        Shipment shipment = processingQueue.poll();
        System.out.println("Memproses: " + shipment);
        processedCount++;
    }

    // Search shipment berdasarkan nomor resi
    public Shipment searchShipment(int id) {
        Shipment shipment = shipmentMap.get(id);
        if (shipment == null) {
            System.out.println("Shipment dengan resi " + id + " tidak ditemukan");
        }
        return shipment;
    }

    // Method untuk menampilkan audit trail
    public void printAuditTrail(int id) {
        Shipment shipment = shipmentMap.get(id);
        if (shipment == null) {
            System.out.println("Shipment tidak ditemukan");
            return;
        }

        System.out.println("\n=== AUDIT TRAIL untuk Resi " + id + " ===");
        for (StatusChange change : shipment.getHistory()) {
            System.out.println("  " + change);
        }
        System.out.println("Status saat ini: " + shipment.getCurrentStatus() + "\n");
    }

    // Validasi transisi status
    private boolean isValidTransition(ShipmentStatus from, ShipmentStatus to) {
        Map<ShipmentStatus, Set<ShipmentStatus>> validTransitions = new HashMap<>();
        validTransitions.put(ShipmentStatus.CREATED,
            Set.of(ShipmentStatus.PICKED_UP, ShipmentStatus.CANCELLED));
        validTransitions.put(ShipmentStatus.PICKED_UP,
            Set.of(ShipmentStatus.IN_TRANSIT));
        validTransitions.put(ShipmentStatus.IN_TRANSIT,
            Set.of(ShipmentStatus.ARRIVED_AT_HUB, ShipmentStatus.FAILED));
        validTransitions.put(ShipmentStatus.ARRIVED_AT_HUB,
            Set.of(ShipmentStatus.OUT_FOR_DELIVERY));
        validTransitions.put(ShipmentStatus.OUT_FOR_DELIVERY,
            Set.of(ShipmentStatus.DELIVERED, ShipmentStatus.FAILED));
        validTransitions.put(ShipmentStatus.DELIVERED, Collections.emptySet());
        validTransitions.put(ShipmentStatus.FAILED,
            Set.of(ShipmentStatus.PICKED_UP));
        validTransitions.put(ShipmentStatus.CANCELLED, Collections.emptySet());

        return validTransitions.getOrDefault(from, Collections.emptySet())
                               .contains(to);
    }
}

// Demo main class
public class ShipmentTrackingDemo {
    public static void main(String[] args) {
        TrackingSystem system = new TrackingSystem();

        // Menambahkan beberapa shipment
        Shipment s1 = new Shipment(1001, "Jakarta");
        Shipment s2 = new Shipment(1002, "Surabaya");
        Shipment s3 = new Shipment(1003, "Bandung");

        system.addShipment(s1);
        system.addShipment(s2);
        system.addShipment(s3);

        // Memproses shipment sesuai urutan
        System.out.println("\n--- Memproses Queue ---");
        system.processShipment();
        system.processShipment();

        // Update status
        System.out.println("\n--- Update Status ---");
        system.updateStatus(1001, "PICKED_UP");
        system.updateStatus(1001, "IN_TRANSIT");
        system.updateStatus(1001, "ARRIVED_AT_HUB");

        // Search shipment
        System.out.println("\n--- Search Shipment ---");
        Shipment found = system.searchShipment(1001);
        System.out.println("Ditemukan: " + found);

        // Cetak audit trail
        system.printAuditTrail(1001);

        // Rollback status
        System.out.println("--- Rollback Status ---");
        system.rollbackStatus(1001);
        system.printAuditTrail(1001);

        // Coba transisi tidak valid
        System.out.println("--- Coba Transisi Invalid ---");
        system.updateStatus(1001, "DELIVERED");
    }
}
