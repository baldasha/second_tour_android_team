package ru.nto.guestmanagement.mobile.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.nto.guestmanagement.mobile.data.RequestSummary
import ru.nto.guestmanagement.mobile.data.formatDate
import ru.nto.guestmanagement.mobile.data.formatInterval
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.common.StatusLabel

@Composable
fun RequestListCard(
    request: RequestSummary,
    index: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag(TestIds.requestsPos(index))
            .semantics(mergeDescendants = false) {
                this.onClick(label = "Открыть заявку") {
                    onClick()
                    true
                }
            }
            .pointerInput(request.id) {
                detectTapGestures(
                    onTap = { onClick() }
                )
            }
                ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 12.dp,
                vertical = 9.dp
            )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier
                        .weight(1f)
                        .testTag(TestIds.REQUEST_NAME),
                    text = request.fullName,
                    style = MaterialTheme.typography.titleSmall,
                )

                Spacer(modifier = Modifier.width(8.dp))

                StatusLabel(
                    status = request.status,
                    tag = TestIds.REQUEST_STATUS,
                )
            }

            Spacer(modifier = Modifier.height(5.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.testTag(TestIds.REQUEST_DATE),
                    text = formatDate(request.validFrom),
                    style = MaterialTheme.typography.bodySmall,
                )

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    modifier = Modifier.testTag(TestIds.REQUEST_TIME),
                    text = formatInterval(
                        request.validFrom,
                        request.validTo
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}