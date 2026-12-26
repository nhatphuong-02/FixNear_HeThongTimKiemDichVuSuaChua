package com.example.fixnear.features.technician.assignment

import android.view.View
import android.widget.TextView
import com.example.fixnear.core.constants.repair.AssignStatus
import com.example.fixnear.databinding.ActivityAssignmentDetailBinding
import com.example.fixnear.features.technician.assignment.logic.AssignmentActionPolicy

/**
 * Only renders controls. It neither fetches data nor decides whether the API permits a mutation.
 */
internal class AssignmentActionRenderer(
    private val binding: ActivityAssignmentDetailBinding,
    private val groupChat: TextView,
) {
    private fun show(view: View, visible: Boolean) {
        view.visibility = if (visible) View.VISIBLE else View.GONE
    }

    fun hideAllActions() {
        listOf(
                binding.btnViewRepairQuotes,
                binding.btnStartSurvey,
                binding.layoutSurveyForm,
                binding.tvSurveyDone,
                binding.btnCreateQuote,
                binding.btnRepairProgress,
                groupChat,
            )
            .forEach { it.visibility = View.GONE }
    }

    fun render(state: AssignmentDetailUiState) {
        val actions =
            AssignmentActionPolicy.evaluate(
                state.fresh,
                state.assignment?.assignmentStatus,
                state.repairStatus,
                state.surveyLoaded,
                state.surveyExists,
            )
        show(groupChat, actions.groupChat)
        show(binding.btnViewRepairQuotes, actions.viewQuotes)
        show(binding.btnStartSurvey, actions.startSurvey)
        show(binding.layoutSurveyForm, actions.surveyForm)
        show(binding.tvSurveyDone, actions.surveyDone)
        show(binding.btnSaveSurvey, actions.saveSurvey)
        show(binding.btnCreateQuote, actions.createQuote)
        show(binding.btnRepairProgress, actions.repairProgress)
        updateEnabled(state)
    }

    fun updateEnabled(state: AssignmentDetailUiState) {
        val enabled =
            !state.busy &&
                state.fresh &&
                state.assignment?.assignmentStatus == AssignStatus.ACCEPTED
        val canEditSurvey = enabled && state.surveyLoaded && !state.surveyExists
        binding.btnStartSurvey.isEnabled = enabled
        binding.btnSaveSurvey.isEnabled = canEditSurvey
        binding.btnCreateQuote.isEnabled = enabled && state.surveyLoaded && state.surveyExists
        binding.edtDiagnosis.isEnabled = canEditSurvey
        binding.edtRecommendation.isEnabled = canEditSurvey
        listOf(
                binding.btnRepairProgress,
                groupChat,
                binding.btnViewInvoice,
                binding.btnViewPayment,
                binding.btnViewRepairQuotes,
            )
            .forEach { it.isEnabled = enabled }
    }
}
