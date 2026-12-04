package ru.unik.oop.ecosystem.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Симуляция экосистемы на решётке.
 *
 * <p>Состояние: решётка с травой и водой плюс существа двух видов.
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
    private final MapSpec mapSpec;
    private final long seed;
    private final Random random;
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
        this(seed, config, MapSpec.meadow());
    }

    /**
     * Создаёт симуляцию на карте, сгенерированной по параметрам.
     *
     * @param seed   зерно генератора
     * @param config параметры симуляции
     * @param mapSpec параметры карты
     */
    public Simulation(long seed, SimulationConfig config, MapSpec mapSpec) {
        this.config = Objects.requireNonNull(config, "config");
        this.mapSpec = Objects.requireNonNull(mapSpec, "mapSpec");
        this.seed = seed;
        this.random = new Random(seed);
        this.grid = new Grid(config.width(), config.height());
        MapGenerator.fill(grid, config, mapSpec, new Random(seed));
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
     * @return параметры карты
     */
    public MapSpec mapSpec() {
        return mapSpec;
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
     * Ставит существо в свободную клетку суши.
     *
     * @param species вид
     * @param position клетка
     * @param energy стартовая энергия, больше нуля
     * @param age    стартовый возраст, не меньше нуля
     * @return номер нового существа
     * @throws InvalidMoveException если клетка вне решётки, занята или вода
     * @throws IllegalArgumentException если энергия или возраст недопустимы
     */
    public int placeCreature(Species species, Position position, int energy, int age) {
        Objects.requireNonNull(species, "species");
        if (!grid.contains(position)) {
            throw new InvalidMoveException("Клетка " + position + " вне решётки");
        }
        if (grid.isWater(position)) {
            throw new InvalidMoveException("Клетка " + position + " — вода");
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
        for (int i = 0; i < herbivores; i++) {
            placeRandom(Species.HERBIVORE);
        }
        for (int i = 0; i < predators; i++) {
            placeRandom(Species.PREDATOR);
        }
    }

    /**
     * Перемещает существо на заданное смещение.
     *
     * @param id номер существа
     * @param dx смещение по горизонтали
     * @param dy смещение по вертикали
     * @throws IllegalArgumentException если существа с таким номером нет
     * @throws InvalidMoveException     если клетка вне решётки, занята или вода
     */
    public void moveCreature(int id, int dx, int dy) {
        Creature creature = requireCreature(id);
        Position target = creature.position().plus(dx, dy);
        if (!grid.contains(target)) {
            throw new InvalidMoveException("Клетка " + target + " вне решётки");
        }
        if (grid.isWater(target)) {
            throw new InvalidMoveException("Клетка " + target + " — вода");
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
     * @throws IllegalArgumentException если клетка вне решётки, вода или уровень недопустим
     */
    public void setVegetation(Position position, int level) {
        if (!grid.contains(position)) {
            throw new IllegalArgumentException("Клетка " + position + " вне решётки");
        }
        if (grid.isWater(position)) {
            throw new IllegalArgumentException("Клетка " + position + " — вода");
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
        generation++;
        List<Event> events = new ArrayList<>();

        Map<Integer, Position> targets = new LinkedHashMap<>();
        List<Hunt> hunts = new ArrayList<>();
        Set<Position> claimed = new HashSet<>();
        chooseActions(targets, hunts, claimed);
        int deaths = applyHunts(hunts, events);
        applyMoves(targets, events);
        feedHerbivores(events);
        spendEnergyAndGrow();
        deaths += removeDead(events);
        int births = reproduce(events);
        growVegetation();

        GenerationStats stats = statistics(births, deaths);
        history.add(stats);
        return new GenerationResult(generation, events, stats);
    }

    /**
     * @return статистика текущего состояния без пересчёта поколения
     */
    public GenerationStats snapshotStats() {
        return statistics(0, 0);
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
        claimed.add(target);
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

    /** Существа занимают выбранные клетки. */
    private void applyMoves(Map<Integer, Position> targets, List<Event> events) {
        grid.clearOccupants();
        for (Creature creature : creatures.values()) {
            Position target = targets.get(creature.id());
            if (target != null && !target.equals(creature.position())) {
                events.add(new Event.Moved(creature.id(), creature.species(),
                        creature.position(), target));
                creature.moveTo(target);
            }
            grid.setOccupant(creature.position(), creature.id());
        }
    }

    /** Травоядные едят траву на своей клетке. */
    private void feedHerbivores(List<Event> events) {
        for (Creature creature : creatures.values()) {
            if (creature.species() != Species.HERBIVORE) {
                continue;
            }
            int available = grid.vegetationAt(creature.position());
            if (available == 0) {
                continue;
            }
            int eaten = Math.min(available, config.biteSize());
            grid.setVegetation(creature.position(), available - eaten);
            int gain = eaten * config.energyPerVegetation();
            creature.gainEnergy(gain, config.herbivore().maxEnergy());
            events.add(new Event.AtePlant(creature.id(), creature.position(), eaten, gain));
        }
    }

    /** Расход энергии и старение. */
    private void spendEnergyAndGrow() {
        for (Creature creature : creatures.values()) {
            creature.spendEnergy(config.rules(creature.species()).metabolism());
            creature.growOlder();
        }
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

    /** Трава подрастает до максимума. */
    private void growVegetation() {
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                Position position = new Position(x, y);
                if (grid.isWater(position)) {
                    continue;
                }
                int grown = Math.min(config.maxVegetation(),
                        grid.vegetationAt(position) + config.vegetationGrowth());
                grid.setVegetation(position, grown);
            }
        }
    }

    private GenerationStats statistics(int births, int deaths) {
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
        int vegetation = 0;
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                vegetation += grid.vegetationAt(new Position(x, y));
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

    private void placeRandom(Species species) {
        List<Position> free = new ArrayList<>();
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                Position position = new Position(x, y);
                if (grid.isLand(position) && grid.occupantAt(position) == -1) {
                    free.add(position);
                }
            }
        }
        if (free.isEmpty()) {
            return;
        }
        Position position = free.get(random.nextInt(free.size()));
        placeCreature(species, position, config.rules(species).startEnergy(), 0);
    }

    private Creature requireCreature(int id) {
        Creature creature = creatures.get(id);
        if (creature == null) {
            throw new IllegalArgumentException("Нет существа с номером " + id);
        }
        return creature;
    }

    /** Задуманная охота: кто, кого и с какой энергией. */
    private record Hunt(int preyId, int predatorId, int preyEnergy, Position cell) {
    }
}
