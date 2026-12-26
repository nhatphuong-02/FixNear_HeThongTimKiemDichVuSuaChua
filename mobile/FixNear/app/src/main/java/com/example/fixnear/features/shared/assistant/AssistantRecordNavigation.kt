package com.example.fixnear.features.shared.assistant

import android.app.Activity
import android.content.Intent
import com.example.fixnear.core.session.SessionManager
import com.example.fixnear.data.dto.assistant.AssistantRecord

internal fun Activity.openAssistantRecord(r: AssistantRecord) {
    val role = SessionManager(this).getRoleType()
    val target =
        when (r.target) {
            "warranty",
            "warrantyRequest" ->
                Intent(
                        this,
                        com.example.fixnear.features.shared.warranty.WarrantyDetailActivity::class
                            .java,
                    )
                    .putExtra("kind", if (r.target == "warranty") "warranty" else "request")
                    .putExtra("id", r.targetId)
            "repairRequest" ->
                when (role) {
                    1 ->
                        Intent(
                                this,
                                com.example.fixnear.features.customer.repair
                                        .CustomerRepairDetailActivity::class
                                    .java,
                            )
                            .putExtra("REPAIR_REQUEST_ID", r.targetId)
                    2 ->
                        Intent(
                                this,
                                com.example.fixnear.features.manager.repair
                                        .ManagerRepairDetailActivity::class
                                    .java,
                            )
                            .putExtra("REPAIR_REQUEST_ID", r.targetId)
                            .putExtra("SHOP_ID", r.shopId ?: 0)
                    else ->
                        Intent(
                            this,
                            com.example.fixnear.features.technician.assignment
                                    .AssignmentActivity::class
                                .java,
                        )
                }
            "quote" ->
                when (role) {
                    1 ->
                        Intent(
                                this,
                                com.example.fixnear.features.customer.quote
                                        .CustomerQuoteDetailActivity::class
                                    .java,
                            )
                            .putExtra("QUOTE_ID", r.targetId)
                    3 ->
                        Intent(
                                this,
                                com.example.fixnear.features.technician.quote
                                        .QuoteDetailActivity::class
                                    .java,
                            )
                            .putExtra("quoteId", r.targetId)
                    else ->
                        Intent(
                                this,
                                com.example.fixnear.features.shared.operations
                                        .QuoteReadActivity::class
                                    .java,
                            )
                            .putExtra("QUOTE_ID", r.targetId)
                }
            "invoice" ->
                Intent(
                        this,
                        com.example.fixnear.features.shared.operations.BillingActivity::class.java,
                    )
                    .putExtra("REPAIR_REQUEST_ID", r.repairRequestId)
                    .putExtra("SHOP_ID", r.shopId ?: 0)
            "complaint" ->
                Intent(
                        this,
                        com.example.fixnear.features.shared.operations.ComplaintsActivity::class
                            .java,
                    )
                    .putExtra("id", r.targetId)
            "proposal" ->
                Intent(
                        this,
                        com.example.fixnear.features.shared.operations
                                .CatalogProposalsActivity::class
                            .java,
                    )
                    .putExtra("id", r.targetId)
            "partnerRequest" ->
                Intent(
                        this,
                        com.example.fixnear.features.partner.requests.PartnerRequestsActivity::class
                            .java,
                    )
                    .putExtra("REQUEST_ID", r.targetId)
            "assignment" ->
                Intent(
                        this,
                        com.example.fixnear.features.technician.assignment
                                .AssignmentDetailActivity::class
                            .java,
                    )
                    .putExtra("assignmentId", r.targetId)
            "shop" ->
                if (role == 1)
                    Intent(
                            this,
                            com.example.fixnear.features.customer.shop.ShopDetailActivity::class
                                .java,
                        )
                        .putExtra("SHOP_ID", r.targetId)
                else
                    Intent(
                            this,
                            com.example.fixnear.features.shared.operations
                                    .ShopWorkspaceActivity::class
                                .java,
                        )
                        .putExtra("SHOP_ID", r.targetId)
                        .putExtra("SHOP_NAME", r.title)
            else ->
                Intent(
                    this,
                    com.example.fixnear.features.shared.operations.WorkflowHubActivity::class.java,
                )
        }
    startActivity(target)
}
