package juribox.service;

import juribox.model.Case;

import java.util.Comparator;

/**
 * Strategy interface defining how pending cases are prioritized before slot allocation.
 */
public interface SchedulingStrategy {
    String getStrategyName();

    Comparator<Case> getCaseComparator();

    /**
     * Prioritizes cases by Priority weight, polymorphic urgency score, and shorter duration.
     */
    class UrgencyFirstStrategy implements SchedulingStrategy {
        @Override
        public String getStrategyName() {
            return "Urgency-First (Priority & Polymorphic Score)";
        }

        @Override
        public Comparator<Case> getCaseComparator() {
            return Comparator.naturalOrder();
        }
    }

    /**
     * Packs shorter hearings first to maximize daily courtroom slot throughput.
     */
    class ShortestDurationStrategy implements SchedulingStrategy {
        @Override
        public String getStrategyName() {
            return "Throughput-First (Shortest Hearing First)";
        }

        @Override
        public Comparator<Case> getCaseComparator() {
            return Comparator.comparingInt(Case::getDurationSlots)
                    .thenComparing(Comparator.naturalOrder());
        }
    }
}
