import type { DocData } from "./firestoreRest";

// A refund shortfall can be repaid. Never release unrelated funds held for review.
export function settleHolds(
  before: DocData | undefined, rawCoins: number, rawGems: number,
  addedCoinDebt = 0, addedGemDebt = 0
) {
  const priorCoins = Number(before?.refundDebtCoins ?? 0);
  const priorGems = Number(before?.refundDebtGems ?? 0);
  const refundDebtCoins = Math.min(priorCoins + addedCoinDebt, Math.max(0, -rawCoins));
  const refundDebtGems = Math.min(priorGems + addedGemDebt, Math.max(0, -rawGems));
  const heldCoins = Math.max(0, Number(before?.heldCoins ?? 0) - priorCoins) + refundDebtCoins;
  const heldGems = Math.max(0, Number(before?.heldGems ?? 0) - priorGems) + refundDebtGems;
  const pendingSpendConflict = rawCoins + refundDebtCoins < 0 || rawGems + refundDebtGems < 0;
  const heldReason = !pendingSpendConflict && heldCoins === 0 && heldGems === 0
    ? "" : String(before?.heldReason ?? "") ||
      (refundDebtCoins || refundDebtGems ? "Keep practicing to cover the remaining refund balance." : "");
  return { refundDebtCoins, refundDebtGems, heldCoins, heldGems, heldReason, pendingSpendConflict };
}
