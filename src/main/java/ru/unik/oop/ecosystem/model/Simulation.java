package ru.unik.oop.ecosystem.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Симуляция экосистемы на решётке.
 *
 * <p>Состояние состоит из решётки с растительностью и существ двух видов:
 * травоядных и хищников. Каждое существо имеет энергию и возраст.
 * Одно поколение ({@link #step()}) пересчитывается целиком из предыдущего
 * состояния: сначала фиксируется снимок, затем по нему определяются
 * намерения существ, и только после этого изменения применяются к решётке.
 * Механика ничего не печатает: она возвращает {@link GenerationResult}
 * с событиями и статистикой, а вывод выполняет отдельный слой.</p>
 *
 * <p>Все случайные решения (стартовая растительность, порядок обхода
 * соседних клеток) берутся из одного генератора, созданного с заданным
 * зерном. Одинаковое зерно и одинаковая конфигурация дают одинаковую
 * партию.</p>
 *
 * <p>Правила поколения:</p>
 * <ol>
 *   <li>Хищник, у которого в соседней клетке есть травоядное, атакует его:
 *       жертва не успевает уйти, хищник занимает её клетку и получает энергию.</li>
 *   <li>Остальные существа выбирают клетку: травоядное — соседнюю с самой
 *       богатой растительностью, иначе остаётся на месте; хищник без добычи
 *       уходит в случайную свободную соседнюю клетку, иначе остаётся.</li>
 *   <li>Травоядное съедает часть растительности своей клетки и получает энергию.</li>
 *   <li>Каждое существо тратит энергию на обмен веществ и становится старше на поколение.</li>
 *   <li>Существо гибнет при нулевой энергии или при превышении предельного возраста.</li>
 *   <li>Существо с достаточной энергией и зрелым возрастом оставляет потомка
 *       в свободной соседней клетке, если она есть.</li>
 *   <li>Растительность каждой клетки подрастает до максимума.</li>
 * </ol>
 */
public final class Simulation {

    private final SimulationConfig config;
    private final long seed;
    private final Random random;
    private final Grid grid;
    private final MapSpec mapSpec;
    private final NavigableMap<Integer, Creature> creatures = new TreeMap<>();
    private final List<GenerationStats> history = new ArrayList<>();
    private int nextId = 1;
    private int generation;

    /**
     * Создаёт симуляцию с заданным зерном и конфигурацией.
     *
     * <p>Стартовая растительность клеток выбирается генератором случайных
     * чисел в диапазоне {@code 0..initialVegetationMax}.</p>
     *
     * @param seed   зерно генератора случайных чисел
     * @param config параметры симуляции
     */
    public Simulation(long seed, SimulationConfig config) {
        this(seed, config, null);
    }

    /**
     * Создаёт симуляцию с картой, сгенерированной по параметрам.
     *
     * <p>Карта строится отдельным генератором с тем же зерном, поэтому
     * одинаковая карта и одинаковое зерно дают одинаковую партию.</p>
     *
     * @param seed   зерно генератора случайных чисел
     * @param config параметры симуляции
     * @param spec   параметры карты или {@code null} для ровной случайной травы
     */
    public Simulation(long seed, SimulationConfig config, MapSpec spec) {
        this.config = Objects.requireNonNull(config, "config");
        this.seed = seed;
        this.random = new Random(seed);
        this.grid = new Grid(config.width(), config.height());
        if (spec != null) {
            MapGenerator.fill(grid, config, spec, new Random(seed));
            this.mapSpec = spec;
        } else {
            for (int y = 0; y < config.height(); y++) {
                for (int x = 0; x < config.width(); x++) {
                    int level = config.initialVegetationMax() == 0
                            ? 0
                            : random.nextInt(config.initialVegetationMax() + 1);
                    grid.setVegetation(new Position(x, y), level);
                }
            }
            this.mapSpec = null;
        }
    }

    /**
     * @return зерно генератора случайных чисел
     */
    public long seed() {
        return seed;
    }

    /**
     * @return параметры карты или {@code null}, если карта не генерировалась
     */
    public MapSpec mapSpec() {
        return mapSpec;
    }

    /**
     * @return конфигурация симуляции
     */
    public SimulationConfig config() {
        return config;
    }

    /**
     * @return номер последнего пересчитанного поколения (0 до первого шага)
     */
    public int generation() {
        return generation;
    }

    /**
     * Возвращает решётку для чтения. Изменять состояние следует только
     * методами симуляции.
     *
     * @return решётка симуляции
     */
    public Grid grid() {
        return grid;
    }

    /**
     * @return неизменяемое представление всех живых существ
     */
    public Collection<Creature> creatures() {
        return Collections.unmodifiableCollection(creatures.values());
    }

    /**
     * @param id идентификатор существа
     * @return существо, если оно живо
     */
    public Optional<Creature> creature(int id) {
        return Optional.ofNullable(creatures.get(id));
    }

    /**
     * @return история статистики по пересчитанным поколениям
     */
    public List<GenerationStats> history() {
        return List.copyOf(history);
    }

    /**
     * Размещает травоядное в свободной клетке.
     *
     * @param position клетка
     * @param energy   стартовая энергия
     * @param age      стартовый возраст
     * @return идентификатор нового существа
     * @throws InvalidMoveException     если клетка вне решётки или занята
     * @throws IllegalArgumentException если энергия неположительна или возраст отрицателен
     */
    public int placeHerbivore(Position position, int energy, int age) {
        return placeCreature(Species.HERBIVORE, position, energy, age);
    }

    /**
     * Размещает хищника в свободной клетке.
     *
     * @param position клетка
     * @param energy   стартовая энергия
     * @param age      стартовый возраст
     * @return идентификатор нового существа
     * @throws InvalidMoveException     если клетка вне решётки или занята
     * @throws IllegalArgumentException если энергия неположительна или возраст отрицателен
     */
    public int placePredator(Position position, int energy, int age) {
        return placeCreature(Species.PREDATOR, position, energy, age);
    }

    /**
     * Размещает существо указанного вида в свободной клетке.
     *
     * @param species  вид существа
     * @param position клетка
     * @param energy   стартовая энергия
     * @param age      стартовый возраст
     * @return идентификатор нового существа
     * @throws InvalidMoveException     если клетка вне решётки или занята
     * @throws IllegalArgumentException если энергия неположительна или возраст отрицателен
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
        creatures.put(id, new Creature(id, species, position, energy, age));
        grid.setOccupant(position, id);
        return id;
    }

    /**
     * Удаляет существо с решётки.
     *
     * @param id идентификатор существа
     * @throws UnknownCreatureException если существа с таким идентификатором нет
     */
    public void removeCreature(int id) {
        Creature creature = creatures.remove(id);
        if (creature == null) {
            throw new UnknownCreatureException(id);
        }
        grid.setOccupant(creature.position(), -1);
    }

    /**
     * Задаёт уровень растительности клетки.
     *
     * @param position клетка
     * @param level    уровень от нуля до {@link SimulationConfig#maxVegetation()}
     * @throws IllegalArgumentException если клетка вне решётки или уровень недопустим
     */
    public void setVegetation(Position position, int level) {
        if (!grid.contains(position)) {
            throw new IllegalArgumentException("Клетка " + position + " вне решётки");
        }
        if (level < 0 || level > config.maxVegetation()) {
            throw new IllegalArgumentException("Уровень растительности должен быть в диапазоне 0.."
                    + config.maxVegetation() + ", получено " + level);
        }
        if (grid.isWater(position)) {
            throw new IllegalArgumentException("Клетка " + position + " — вода, "
                    + "растительности на ней быть не может");
        }
        grid.setVegetation(position, level);
    }

    /**
     * Перемещает существо на заданное смещение (ручное управление).
     *
     * <p>Ход выполняется сразу и не является частью пересчёта поколения.</p>
     *
     * @param id идентификатор существа
     * @param dx смещение по горизонтали
     * @param dy смещение по вертикали
     * @throws UnknownCreatureException если существа с таким идентификатором нет
     * @throws InvalidMoveException     если целевая клетка вне решётки или занята
     */
    public void moveCreature(int id, int dx, int dy) {
        Creature creature = creatures.get(id);
        if (creature == null) {
            throw new UnknownCreatureException(id);
        }
        Position target = creature.position().plus(dx, dy);
        if (!grid.contains(target)) {
            throw new InvalidMoveException("Клетка " + target + " вне решётки");
        }
        if (grid.isWater(target)) {
            throw new InvalidMoveException("Клетка " + target + " — вода, туда нельзя");
        }
        if (grid.occupantAt(target) != -1) {
            throw new InvalidMoveException("Клетка " + target + " уже занята");
        }
        grid.setOccupant(creature.position(), -1);
        grid.setOccupant(target, id);
        creature.moveTo(target);
    }

    /**
     * Заполняет решётку случайными существами в свободные клетки.
     *
     * <p>Использует тот же генератор с зерном симуляции, поэтому результат
     * воспроизводим.</p>
     *
     * @param herbivores число травоядных
     * @param predators  число хищников
     */
    public void populateRandom(int herbivores, int predators) {
        for (int i = 0; i < herbivores; i++) {
            placeRandomCreature(Species.HERBIVORE);
        }
        for (int i = 0; i < predators; i++) {
            placeRandomCreature(Species.PREDATOR);
        }
    }

    /**
     * Пересчитывает одно поколение.
     *
     * @return события и статистика нового поколения
     */
    public GenerationResult step() {
        generation++;
        List<Event> events = new ArrayList<>();
        int births = 0;
        int deaths = 0;

        List<Creature> order = new ArrayList<>(creatures.values());
        Map<Integer, Position> startPositions = new HashMap<>();
        Map<Integer, Integer> startEnergy = new HashMap<>();
        for (Creature creature : order) {
            startPositions.put(creature.id(), creature.position());
            startEnergy.put(creature.id(), creature.energy());
        }

        int[][] claims = new int[config.height()][config.width()];
        for (int[] row : claims) {
            Arrays.fill(row, -1);
        }
        Map<Integer, Position> moves = new TreeMap<>();
        Map<Integer, Integer> caught = new TreeMap<>();
        Set<Integer> claimed = new HashSet<>();

        // 1. Хищники выбирают добычу по снимку предыдущего состояния.
        for (Creature predator : order) {
            if (predator.species() != Species.PREDATOR) {
                continue;
            }
            for (Position neighbor : shuffledNeighbors(predator.position())) {
                if (isClaimed(claims, neighbor)) {
                    continue;
                }
                int occupantId = grid.occupantAt(neighbor);
                if (occupantId == -1) {
                    continue;
                }
                Creature other = creatures.get(occupantId);
                if (other != null && other.species() == Species.HERBIVORE) {
                    claims[neighbor.y()][neighbor.x()] = predator.id();
                    moves.put(predator.id(), neighbor);
                    caught.put(occupantId, predator.id());
                    claimed.add(predator.id());
                    break;
                }
            }
        }

        // 2. Остальные существа выбирают клетку назначения.
        for (Creature creature : order) {
            if (claimed.contains(creature.id()) || caught.containsKey(creature.id())) {
                continue;
            }
            Position target = chooseTarget(creature, claims);
            if (target == null) {
                continue; // все клетки заняты — гибель от давки ниже
            }
            claims[target.y()][target.x()] = creature.id();
            moves.put(creature.id(), target);
        }

        // 3. Применение охоты: жертва съедена, хищник получает энергию.
        for (Map.Entry<Integer, Integer> entry : caught.entrySet()) {
            Creature prey = creatures.remove(entry.getKey());
            Creature predator = creatures.get(entry.getValue());
            int gain = config.predatorBaseGain()
                    + (int) Math.round(startEnergy.get(prey.id()) * config.predatorGainRatio());
            predator.gainEnergy(gain, config.maxEnergy(Species.PREDATOR));
            events.add(new Event.AteCreature(predator.id(), prey.id(),
                    startPositions.get(prey.id()), gain));
            deaths++;
        }

        // 4. Применение перемещений.
        grid.clearOccupants();
        for (Creature creature : order) {
            if (!creatures.containsKey(creature.id())) {
                continue; // съедена
            }
            Position target = moves.get(creature.id());
            if (target == null) {
                creatures.remove(creature.id());
                events.add(new Event.Died(creature.id(), creature.species(),
                        creature.position(), Event.DeathCause.CROWDED));
                deaths++;
                continue;
            }
            if (!creature.position().equals(target)) {
                events.add(new Event.Moved(creature.id(), creature.species(),
                        creature.position(), target));
                creature.moveTo(target);
            }
            grid.setOccupant(target, creature.id());
        }

        // 5. Питание травоядных.
        for (Creature creature : creatures.values()) {
            if (creature.species() != Species.HERBIVORE) {
                continue;
            }
            int available = grid.vegetationAt(creature.position());
            if (available <= 0) {
                continue;
            }
            int amount = Math.min(available, config.biteSize());
            grid.setVegetation(creature.position(), available - amount);
            int gain = amount * config.energyPerVegetation();
            creature.gainEnergy(gain, config.maxEnergy(Species.HERBIVORE));
            events.add(new Event.AtePlant(creature.id(), creature.position(), amount, gain));
        }

        // 6. Обмен веществ и старение.
        for (Creature creature : creatures.values()) {
            creature.spendEnergy(config.metabolism(creature.species()));
            creature.ageOneGeneration();
        }

        // 7. Естественная гибель.
        Iterator<Creature> iterator = creatures.values().iterator();
        while (iterator.hasNext()) {
            Creature creature = iterator.next();
            Event.DeathCause cause = null;
            if (creature.energy() <= 0) {
                cause = Event.DeathCause.STARVATION;
            } else if (creature.age() > config.maxAge(creature.species())) {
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

        // 8. Размножение.
        for (Creature parent : new ArrayList<>(creatures.values())) {
            Species species = parent.species();
            if (parent.energy() < config.reproThreshold(species)
                    || parent.age() < config.maturityAge(species)) {
                continue;
            }
            Position free = freeNeighbor(parent.position());
            if (free == null) {
                continue;
            }
            int childId = nextId++;
            creatures.put(childId, new Creature(childId, species, free,
                    config.childEnergy(species), 0));
            grid.setOccupant(free, childId);
            parent.spendEnergy(config.reproCost(species));
            events.add(new Event.Born(parent.id(), childId, species, free));
            births++;
        }

        // 9. Рост растительности.
        for (int y = 0; y < config.height(); y++) {
            for (int x = 0; x < config.width(); x++) {
                Position position = new Position(x, y);
                int grown = Math.min(config.maxVegetation(),
                        grid.vegetationAt(position) + config.vegetationGrowth());
                grid.setVegetation(position, grown);
            }
        }

        // 10. Статистика поколения.
        GenerationStats stats = computeStats(births, deaths);
        history.add(stats);
        return new GenerationResult(generation, events, stats);
    }

    /**
     * Возвращает статистику текущего состояния без пересчёта поколения.
     * Счётчики рождений и смертей в ней равны нулю.
     *
     * @return снимок статистики
     */
    public GenerationStats snapshotStats() {
        return computeStats(0, 0);
    }

    private Position chooseTarget(Creature creature, int[][] claims) {
        Position position = creature.position();
        List<Position> neighbors = shuffledNeighbors(position);
        if (creature.species() == Species.HERBIVORE) {
            Position best = null;
            int bestVegetation = 0;
            for (Position candidate : neighbors) {
                if (isClaimed(claims, candidate) || grid.occupantAt(candidate) != -1) {
                    continue;
                }
                int vegetation = grid.vegetationAt(candidate);
                if (vegetation > bestVegetation) {
                    bestVegetation = vegetation;
                    best = candidate;
                }
            }
            if (best != null) {
                return best;
            }
        } else {
            for (Position candidate : neighbors) {
                if (isClaimed(claims, candidate) || grid.occupantAt(candidate) != -1) {
                    continue;
                }
                return candidate;
            }
        }
        if (!isClaimed(claims, position)) {
            return position;
        }
        return null;
    }

    private Position freeNeighbor(Position position) {
        for (Position candidate : shuffledNeighbors(position)) {
            if (grid.occupantAt(candidate) == -1) {
                return candidate;
            }
        }
        return null;
    }

    private List<Position> shuffledNeighbors(Position position) {
        List<Position> neighbors = new ArrayList<>(grid.passableNeighbors(position));
        Collections.shuffle(neighbors, random);
        return neighbors;
    }

    private boolean isClaimed(int[][] claims, Position position) {
        return claims[position.y()][position.x()] != -1;
    }

    private void placeRandomCreature(Species species) {
        List<Position> free = freeCells();
        if (free.isEmpty()) {
            return;
        }
        Position position = free.get(random.nextInt(free.size()));
        placeCreature(species, position, config.initialEnergy(species), 0);
    }

    private List<Position> freeCells() {
        List<Position> free = new ArrayList<>();
        for (int y = 0; y < config.height(); y++) {
            for (int x = 0; x < config.width(); x++) {
                Position position = new Position(x, y);
                if (grid.occupantAt(position) == -1 && !grid.isWater(position)) {
                    free.add(position);
                }
            }
        }
        return free;
    }

    private GenerationStats computeStats(int births, int deaths) {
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
        for (int y = 0; y < config.height(); y++) {
            for (int x = 0; x < config.width(); x++) {
                vegetation += grid.vegetationAt(new Position(x, y));
            }
        }
        return new GenerationStats(generation, herbivores, predators, vegetation,
                herbivores == 0 ? 0.0 : (double) herbivoreEnergy / herbivores,
                predators == 0 ? 0.0 : (double) predatorEnergy / predators,
                births, deaths);
    }
}
