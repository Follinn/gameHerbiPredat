package ru.unik.oop.ecosystem.model;

import java.io.*;
import java.nio.file.*;

/** Версия 1 двоичного формата ECO. Все числа записываются в порядке big-endian. */
final class Snapshot {
    private static final int MAGIC = 0x45434f31; // ECO1

    static void save(Simulation simulation, Path file) throws IOException {
        Path target = file.toAbsolutePath();
        Path temp = Files.createTempFile(target.getParent(), ".ecosystem-", ".tmp");
        try {
            try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                out.writeInt(MAGIC);
                SimulationConfig c = simulation.config();
                out.writeInt(c.width());
                out.writeInt(c.height());
                out.writeInt(c.maxVegetation());
                out.writeInt(c.vegetationGrowth());
                out.writeInt(c.biteSize());
                out.writeInt(c.energyPerVegetation());
                out.writeDouble(c.predatorGain());
                out.writeInt(c.predatorBonus());
                writeRules(out, c.herbivore());
                writeRules(out, c.predator());
                out.writeLong(simulation.seed());
                simulation.writeState(out);
            }
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    static Simulation load(Path file) throws IOException {
        long size = Files.size(file);
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if (in.readInt() != MAGIC) {
                throw new IOException("Неизвестный формат снимка");
            }
            int width = in.readInt();
            int height = in.readInt();
            long cells = (long) width * height;
            if (width <= 0 || height <= 0 || cells > Integer.MAX_VALUE || cells > size / 4) {
                throw new IOException("Неверные размеры поля в снимке");
            }
            var config = new SimulationConfig(width, height, in.readInt(), in.readInt(),
                    in.readInt(), in.readInt(), in.readDouble(), in.readInt(), readRules(in), readRules(in));
            Simulation result = new Simulation(in.readLong(), config, false);
            result.readState(in);
            if (in.read() != -1) {
                throw new IOException("Лишние данные в конце снимка");
            }
            return result;
        } catch (EOFException ex) {
            throw new IOException("Файл снимка оборван", ex);
        } catch (IllegalArgumentException ex) {
            throw new IOException("Недопустимые параметры снимка", ex);
        }
    }

    private static void writeRules(DataOutput out, SpeciesRules rules) throws IOException {
        out.writeInt(rules.startEnergy());
        out.writeInt(rules.metabolism());
        out.writeInt(rules.maxAge());
        out.writeInt(rules.maturityAge());
        out.writeInt(rules.breedEnergy());
        out.writeInt(rules.breedCost());
        out.writeInt(rules.childEnergy());
        out.writeInt(rules.maxEnergy());
    }

    private static SpeciesRules readRules(DataInput in) throws IOException {
        return new SpeciesRules(in.readInt(), in.readInt(), in.readInt(), in.readInt(),
                in.readInt(), in.readInt(), in.readInt(), in.readInt());
    }

    private Snapshot() {}
}
