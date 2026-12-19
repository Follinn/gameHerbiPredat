package ru.unik.oop.ecosystem.model;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Симуляция экосистемы на решётке.
 *
 * <p>Состояние: решётка с травой плюс существа двух видов.
 * Поколение ({@link #step()}) пересчитывается целиком: сначала все существа
 * выбирают действие по текущему состоянию, потом изменения применяются.
 * Модель ничего не печатает — она возвращает события и статистику.</p>
 *
 * <p>Все случайные решения берутся из одного генератора с зерном симуляции,
 * поэтому одинаковое зерно даёт одинаковую партию.</p>
 *
 * <p>Правила поколения:</p>
 * <ol>
 *   <li>Хищник, рядом с которым есть травоядное, съедает его и занимает клетку.</li>
 *   <li>Остальные идут в соседнюю свободную клетку: травоядное — к самой
 *       богатой травой, хищник — в любую. Если идти некуда, остаются на месте.</li>
 *   <li>Травоядные едят траву своей клетки.</li>
 *   <li>Каждое существо тратит энергию и становится старше.</li>
 *   <li>При нулевой энергии или предельном возрасте существо погибает.</li>
 *   <li>Сытое и зрелое существо оставляет потомка в свободной клетке.</li>
 *   <li>Трава подрастает до максимума.</li>
 * </ol>
 */
public final class Simulation {

    private final SimulationConfig config;
    private final long seed;
    private final SimulationRandom random;
    private final Grid grid;
    private final Map<Integer, Creature> creatures = new TreeMap<>();
    private final List<GenerationStats> history = new ArrayList<>();
    private int nextId = 1;
    private int generation;

    /**
     * Создаёт симуляцию на обычном лугу.
     *
     * @param seed   зерно генератора
     * @param config параметры симуляции
     */
    public Simulation(long seed, SimulationConfig config) {
        this(seed, config, true);
    }

    Simulation(long seed, SimulationConfig config, boolean fillGrass) {
        this.config = Objects.requireNonNull(config, "config");
        this.seed = seed;
        this.random = new SimulationRandom(seed);
        this.grid = new Grid(config.width(), config.height());
        if (!fillGrass) {
            return;
        }
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                grid.setVegetation(new Position(x, y), random.nextInt(config.maxVegetation() + 1));
            }
        }
    }

    /** Создаёт начальное поле и заселяет его пропорционально площади. */
    public static Simulation initialGame(SimulationConfig config, long seed) {
        long area = (long) config.width() * config.height();
        if (area > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Слишком большая решётка");
        }
        int herbivores = Math.max(1, (int) Math.round(area * 0.13));
        int predators = Math.min((int) area - herbivores, Math.max(1, (int) Math.round(area * 0.036)));
        Simulation game = new Simulation(seed, config);
        game.populateRandom(herbivores, predators);
        return game;
    }

    /**
     * @return зерно генератора
     */
    public long seed() {
        return seed;
    }

    /**
     * @return параметры симуляции
     */
    public SimulationConfig config() {
        return config;
    }

    /**
     * @return номер последнего пересчитанного поколения
     */
    public int generation() {
        return generation;
    }

    /**
     * @return решётка для чтения
     */
    public Grid grid() {
        return grid;
    }

    /**
     * @return все живые существа в порядке номеров
     */
    public Collection<Creature> creatures() {
        return Collections.unmodifiableCollection(creatures.values());
    }

    /**
     * @param id номер существа
     * @return существо, если оно живо
     */
    public Optional<Creature> creature(int id) {
        return Optional.ofNullable(creatures.get(id));
    }

    /**
     * @return статистика по пересчитанным поколениям
     */
    public List<GenerationStats> history() {
        return List.copyOf(history);
    }

    /**
     * Ставит существо в свободную клетку.
     *
     * @param species вид
     * @param position клетка
     * @param energy стартовая энергия, больше нуля
     * @param age    стартовый возраст, не меньше нуля
     * @return номер нового существа
     * @throws InvalidMoveException если клетка вне решётки, занята
     * @throws IllegalArgumentException если энергия или возраст недопустимы
     */
    public int placeCreature(Species species, Position position, int energy, int age) {
        Objects.requireNonNull(species, "species");
        if (!grid.contains(position)) {
            throw new InvalidMoveException("Клетка " + position + " вне решётки");
        }
        if (grid.occupantAt(position) != -1) {
            throw new InvalidMoveException("Клетка " + position + " уже занята");
        }
        if (energy <= 0) {
            throw new IllegalArgumentException("Энергия должна быть положительной");
        }
        if (age < 0) {
            throw new IllegalArgumentException("Возраст не может быть отрицательным");
        }
        int id = nextId++;
        Creature creature = new Creature(id, species, position, energy, age);
        creatures.put(id, creature);
        grid.setOccupant(position, id);
        return id;
    }

    /**
     * Заполняет свободные клетки случайными существами.
     *
     * @param herbivores сколько травоядных
     * @param predators  сколько хищников
     */
    public void populateRandom(int herbivores, int predators) {
        List<Position> free = new ArrayList<>();
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                Position position = new Position(x, y);
                if (grid.occupantAt(position) == -1) {
                    free.add(position);
                }
            }
        }
        Collections.shuffle(free, random);
        int herbivoreCount = Math.min(free.size(), Math.max(0, herbivores));
        int predatorCount = Math.min(free.size() - herbivoreCount, Math.max(0, predators));
        for (int i = 0; i < herbivoreCount + predatorCount; i++) {
            Species species = i < herbivoreCount ? Species.HERBIVORE : Species.PREDATOR;
            placeCreature(species, free.get(i), config.rules(species).startEnergy(), 0);
        }
    }

    /**
     * Перемещает существо на заданное смещение.
     *
     * @param id номер существа
     * @param dx смещение по горизонтали
     * @param dy смещение по вертикали
     * @throws IllegalArgumentException если существа с таким номером нет
     * @throws InvalidMoveException     если клетка вне решётки, занята
     */
    public void moveCreature(int id, int dx, int dy) {
        Creature creature = requireCreature(id);
        Position target = creature.position().plus(dx, dy);
        if (!grid.contains(target)) {
            throw new InvalidMoveException("Клетка " + target + " вне решётки");
        }
        if (grid.occupantAt(target) != -1) {
            throw new InvalidMoveException("Клетка " + target + " уже занята");
        }
        grid.setOccupant(creature.position(), -1);
        grid.setOccupant(target, id);
        creature.moveTo(target);
    }

    /**
     * Задаёт уровень растительности клетки.
     *
     * @param position клетка
     * @param level    уровень от нуля до максимума
     * @throws IllegalArgumentException если клетка вне решётки или уровень недопустим
     */
    public void setVegetation(Position position, int level) {
        if (!grid.contains(position)) {
            throw new IllegalArgumentException("Клетка " + position + " вне решётки");
        }
        if (level < 0 || level > config.maxVegetation()) {
            throw new IllegalArgumentException("Уровень травы должен быть в диапазоне 0.."
                    + config.maxVegetation());
        }
        grid.setVegetation(position, level);
    }

    /**
     * Пересчитывает одно поколение.
     *
     * @return события и статистика поколения
     */
    public GenerationResult step() {
        return step(StripeExecutor.SERIAL);
    }

    /** Пересчитывает поколение с применением изменений по полосам поля. */
    public GenerationResult step(StripeExecutor executor) {
        Objects.requireNonNull(executor);
        generation++;
        List<Event> events = new ArrayList<>();

        Map<Integer, Position> targets = new LinkedHashMap<>();
        List<Hunt> hunts = new ArrayList<>();
        Set<Position> claimed = new HashSet<>();
        chooseActions(targets, hunts, claimed);
        int deaths = applyHunts(hunts, events);
        int grass = updateRows(executor, targets, events);
        deaths += removeDead(events);
        int births = reproduce(events);

        GenerationStats stats = statistics(births, deaths, grass);
        history.add(stats);
        return new GenerationResult(generation, events, stats);
    }

    /**
     * @return статистика текущего состояния без пересчёта поколения
     */
    public GenerationStats snapshotStats() {
        int grass = 0;
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                grass += grid.vegetationAt(new Position(x, y));
            }
        }
        return statistics(0, 0, grass);
    }

    /** Каждое существо выбирает, куда пойдёт и кого съест. */
    private void chooseActions(Map<Integer, Position> targets, List<Hunt> hunts,
                               Set<Position> claimed) {
        for (Creature creature : new ArrayList<>(creatures.values())) {
            if (creature.species() == Species.PREDATOR && hunt(creature, targets, hunts, claimed)) {
                continue;
            }
            targets.put(creature.id(), chooseTarget(creature, claimed));
        }
    }

    /** Хищник ищет ближайшую добычу среди соседей. */
    private boolean hunt(Creature predator, Map<Integer, Position> targets, List<Hunt> hunts,
                         Set<Position> claimed) {
        for (Position neighbor : shuffled(grid.neighbors(predator.position()))) {
            if (claimed.contains(neighbor)) {
                continue;
            }
            int occupant = grid.occupantAt(neighbor);
            Creature other = creatures.get(occupant);
            if (other != null && other.species() == Species.HERBIVORE) {
                claimed.add(neighbor);
                targets.put(predator.id(), neighbor);
                hunts.add(new Hunt(other.id(), predator.id(), other.energy(), neighbor));
                return true;
            }
        }
        return false;
    }

    /** Клетка, куда существо пойдёт: лучшая свободная или своя. */
    private Position chooseTarget(Creature creature, Set<Position> claimed) {
        Position best = null;
        int bestVegetation = 0;
        for (Position neighbor : shuffled(grid.neighbors(creature.position()))) {
            if (claimed.contains(neighbor) || grid.occupantAt(neighbor) != -1) {
                continue;
            }
            if (creature.species() == Species.PREDATOR) {
                best = neighbor;
                break;
            }
            int vegetation = grid.vegetationAt(neighbor);
            if (vegetation > bestVegetation) {
                bestVegetation = vegetation;
                best = neighbor;
            }
        }
        Position target = best == null ? creature.position() : best;
        if (best != null) {
            claimed.add(best);
        }
        return target;
    }

    /** Добыча исчезает, хищники получают энергию. */
    private int applyHunts(List<Hunt> hunts, List<Event> events) {
        for (Hunt hunt : hunts) {
            creatures.remove(hunt.preyId());
            Creature predator = creatures.get(hunt.predatorId());
            int gain = config.predatorBonus()
                    + (int) Math.round(hunt.preyEnergy() * config.predatorGain());
            predator.gainEnergy(gain, config.predator().maxEnergy());
            events.add(new Event.AteCreature(hunt.predatorId(), hunt.preyId(),
                    hunt.cell(), gain));
        }
        return hunts.size();
    }

    /** Сначала распределяем животных по конечным клеткам, затем обрабатываем полосы. */
    private int updateRows(StripeExecutor executor, Map<Integer, Position> targets, List<Event> events) {
        Creature[][] arrivals = new Creature[grid.height()][grid.width()];
        for (Creature creature : creatures.values()) {
            Position target = targets.get(creature.id());
            arrivals[target.y()][target.x()] = creature;
            if (!creature.position().equals(target)) {
                events.add(new Event.Moved(creature.id(), creature.species(), creature.position(), target));
            }
        }

        // Для каждой клетки есть только один поток, даже если животное пришло из другой полосы.
        Event.AtePlant[][] meals = new Event.AtePlant[grid.height()][grid.width()];
        int[] grassByRow = new int[grid.height()];
        executor.forRows(grid.height(), (first, end) -> {
            for (int y = first; y < end; y++) {
                grassByRow[y] = updateRow(y, arrivals[y], meals[y]);
            }
        });

        // Все потоки завершили работу. Возвращаем события в порядке номеров животных.
        for (Creature creature : creatures.values()) {
            Position cell = creature.position();
            Event.AtePlant meal = meals[cell.y()][cell.x()];
            if (meal != null) {
                events.add(meal);
            }
        }
        int total = 0;
        for (int grass : grassByRow) {
            total += grass;
        }
        return total;
    }

    /** Обновляет только строку y и возвращает количество травы в ней. */
    private int updateRow(int y, Creature[] arrivals, Event.AtePlant[] meals) {
        int total = 0;
        for (int x = 0; x < grid.width(); x++) {
            Position cell = new Position(x, y);
            Creature creature = arrivals[x];
            int grass = grid.vegetationAt(cell);
            grid.setOccupant(cell, creature == null ? -1 : creature.id());
            if (creature != null) {
                creature.moveTo(cell);
                if (creature.species() == Species.HERBIVORE && grass > 0) {
                    int eaten = Math.min(grass, config.biteSize());
                    int gain = eaten * config.energyPerVegetation();
                    grass -= eaten;
                    creature.gainEnergy(gain, config.herbivore().maxEnergy());
                    meals[x] = new Event.AtePlant(creature.id(), cell, eaten, gain);
                }
                creature.spendEnergy(config.rules(creature.species()).metabolism());
                creature.growOlder();
            }
            int grown = (int) Math.min(config.maxVegetation(), (long) grass + config.vegetationGrowth());
            grid.setVegetation(cell, grown);
            total += grown;
        }
        return total;
    }

    /** Убирает погибших от голода и старости. */
    private int removeDead(List<Event> events) {
        int deaths = 0;
        var iterator = creatures.values().iterator();
        while (iterator.hasNext()) {
            Creature creature = iterator.next();
            SpeciesRules rules = config.rules(creature.species());
            Event.DeathCause cause = null;
            if (creature.energy() <= 0) {
                cause = Event.DeathCause.STARVATION;
            } else if (creature.age() > rules.maxAge()) {
                cause = Event.DeathCause.OLD_AGE;
            }
            if (cause != null) {
                iterator.remove();
                grid.setOccupant(creature.position(), -1);
                events.add(new Event.Died(creature.id(), creature.species(),
                        creature.position(), cause));
                deaths++;
            }
        }
        return deaths;
    }

    /** Сытые и зрелые существа оставляют потомков. */
    private int reproduce(List<Event> events) {
        int births = 0;
        for (Creature parent : new ArrayList<>(creatures.values())) {
            SpeciesRules rules = config.rules(parent.species());
            if (parent.energy() < rules.breedEnergy() || parent.age() < rules.maturityAge()) {
                continue;
            }
            Position free = freeNeighbor(parent.position());
            if (free == null) {
                continue;
            }
            int childId = nextId++;
            creatures.put(childId, new Creature(childId, parent.species(), free,
                    rules.childEnergy(), 0));
            grid.setOccupant(free, childId);
            parent.spendEnergy(rules.breedCost());
            events.add(new Event.Born(parent.id(), childId, parent.species(), free));
            births++;
        }
        return births;
    }

    private GenerationStats statistics(int births, int deaths, int vegetation) {
        int herbivores = 0;
        int predators = 0;
        long herbivoreEnergy = 0;
        long predatorEnergy = 0;
        for (Creature creature : creatures.values()) {
            if (creature.species() == Species.HERBIVORE) {
                herbivores++;
                herbivoreEnergy += creature.energy();
            } else {
                predators++;
                predatorEnergy += creature.energy();
            }
        }
        return new GenerationStats(generation, herbivores, predators, vegetation,
                herbivores == 0 ? 0 : (double) herbivoreEnergy / herbivores,
                predators == 0 ? 0 : (double) predatorEnergy / predators,
                births, deaths);
    }

    private Position freeNeighbor(Position position) {
        for (Position neighbor : shuffled(grid.neighbors(position))) {
            if (grid.occupantAt(neighbor) == -1) {
                return neighbor;
            }
        }
        return null;
    }

    private List<Position> shuffled(List<Position> positions) {
        List<Position> copy = new ArrayList<>(positions);
        Collections.shuffle(copy, random);
        return copy;
    }

    private Creature requireCreature(int id) {
        Creature creature = creatures.get(id);
        if (creature == null) {
            throw new IllegalArgumentException("Нет существа с номером " + id);
        }
        return creature;
    }

    /** Записывает завершённое поколение вместе с историей и состоянием генератора. */
    public void save(Path file) throws IOException {
        Snapshot.save(this, file);
    }

    /** Загружает самостоятельную симуляцию для продолжения с того же места. */
    public static Simulation load(Path file) throws IOException {
        return Snapshot.load(file);
    }

    void writeState(DataOutput out) throws IOException {
        out.writeLong(random.state());
        out.writeInt(nextId);
        out.writeInt(generation);
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                out.writeInt(grid.vegetationAt(new Position(x, y)));
            }
        }
        out.writeInt(creatures.size());
        for (Creature c : creatures.values()) {
            out.writeInt(c.id());
            out.writeByte(c.species().ordinal());
            out.writeInt(c.position().x());
            out.writeInt(c.position().y());
            out.writeInt(c.energy());
            out.writeInt(c.age());
        }
        for (GenerationStats s : history) {
            out.writeInt(s.herbivores());
            out.writeInt(s.predators());
            out.writeInt(s.vegetation());
            out.writeDouble(s.herbivoreEnergy());
            out.writeDouble(s.predatorEnergy());
            out.writeInt(s.births());
            out.writeInt(s.deaths());
        }
    }

    void readState(DataInput in) throws IOException {
        long state = in.readLong();
        nextId = in.readInt();
        generation = in.readInt();
        if (state < 0 || state > SimulationRandom.MASK || nextId < 1 || generation < 0) {
            throw new IOException("Некорректное состояние поколения");
        }
        random.restore(state);
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                setVegetation(new Position(x, y), in.readInt());
            }
        }
        int count = in.readInt();
        if (count < 0 || count >= nextId || count > (long) grid.width() * grid.height()) {
            throw new IOException("Неверная численность в снимке");
        }
        Species[] species = Species.values();
        for (int i = 0; i < count; i++) {
            int id = in.readInt();
            int kind = in.readUnsignedByte();
            Position cell = new Position(in.readInt(), in.readInt());
            int energy = in.readInt();
            int age = in.readInt();
            if (id < 1 || id >= nextId || kind >= species.length || age < 0 || !grid.contains(cell)
                    || grid.occupantAt(cell) != -1 || creatures.containsKey(id)) {
                throw new IOException("Некорректное существо в снимке");
            }
            creatures.put(id, new Creature(id, species[kind], cell, energy, age));
            grid.setOccupant(cell, id);
        }
        for (int i = 0; i < generation; i++) {
            history.add(new GenerationStats(i + 1, in.readInt(), in.readInt(), in.readInt(),
                    in.readDouble(), in.readDouble(), in.readInt(), in.readInt()));
        }
    }

    /** Задуманная охота: кто, кого и с какой энергией. */
    private record Hunt(int preyId, int predatorId, int preyEnergy, Position cell) {
    }
}
