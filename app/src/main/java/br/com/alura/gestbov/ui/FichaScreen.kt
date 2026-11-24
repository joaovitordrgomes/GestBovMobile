package br.com.alura.gestbov.ui

import android.R.attr.shape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.ForestGreen
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.Typography
import com.google.gson.ToNumberPolicy

@Composable
fun Topo(modifier: Modifier = Modifier) {
    Column {
        Row {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Voltar",
                Modifier.size(14.dp)
            )
            Text(
                text = "Voltar para a lista",
                style = Typography.bodyMedium,
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
        Row {
            Text(
                text = "Brinco 1 °",
                style = Typography.headlineLarge,
                color = DarkGreen,
                modifier = Modifier.padding(end = 6.dp)
            )
            Text(
                text = "Nome do Animal",
                style = Typography.headlineLarge,
                color = Color(0XFF1E1E1E),
                modifier = Modifier.padding(end = 6.dp)
            )
            Surface(
                color = PrimaryGreen,
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Text(
                    text = "Ativo",
                    color = ForestGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(
                        horizontal = 10.dp,
                        vertical = 4.dp
                    )
                )
            }
        }
        Text(
            text = "Categoria ° Sexo ° Raça ° Idade",
            color = TextSecondary,
            style = Typography.labelMedium
        )
    }
}

@Composable
fun Conteudo(
    modifier: Modifier = Modifier,
    ) {
    Column {
        Button(
            onClick = {},
            contentPadding = PaddingValues(0.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryGreen,
                contentColor = Surface
            ),
            modifier = Modifier.width(200.dp).height(44.dp)
        ) {
            Icon(
                Icons.Outlined.Book,
                contentDescription = "Pesar",
                tint = Surface ,
                modifier = Modifier.size(20.dp),
            )
            Text(
                modifier = Modifier.padding(horizontal = 16.dp),
                text = "Registrar pesagem",
                style = Typography.labelSmall,
                color = Surface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

        }
        Row {
            Button(
                onClick = {},
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Surface
                )
            ) {
                Icon(
                    Icons.Outlined.Vaccines,
                    contentDescription = "Aplicar Medicamento",
                    tint = PrimaryGreen,
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .size(20.dp)
                )
                Text(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    text = "Aplicar Medicamento",
                    style = Typography.labelSmall,
                    color = PrimaryGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

            }
            Button(
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = {},
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Surface
                )
            ) {
                Icon(
                    Icons.Outlined.Book,
                    contentDescription = "Protocolo",
                    tint = PrimaryGreen ,
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .size(20.dp)
                )
                Text(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    text = "Aplicar protocolo",
                    style = Typography.labelSmall,
                    color = PrimaryGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

            }
        }
    }
}



@Preview
@Composable
private fun TopoPreview() {
    Topo()
}

@Preview
@Composable
private fun ConteudoPreview() {
    Conteudo()
}