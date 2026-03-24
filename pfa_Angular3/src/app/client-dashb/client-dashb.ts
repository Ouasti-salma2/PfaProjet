import { Component, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PieceService, PieceType } from '../services/piece';
import { Router } from '@angular/router';
import { ConditionService } from '../services/condition.service';

@Component({
  selector: 'app-client-dashb',
  templateUrl: './client-dashb.html',
  styleUrl: './client-dashb.scss',
  standalone: true,
  imports: [CommonModule, FormsModule],
})
export class ClientDashb {

  pieces: any[] = [];
  pieceTypes: PieceType[] = [];
  private refreshTimer: any;

  constructor(
    private pieceService: PieceService,
    private router: Router,
    private cd: ChangeDetectorRef,
    private conditionService: ConditionService
  ) {}

  ngOnInit() {
    this.loadPieceTypes();

    // ✅ Rafraîchir toutes les minutes (synchronisé avec Hangfire)
    this.refreshTimer = setInterval(() => {
      this.loadEtatsEquipements().then(() => {
        this.cd.detectChanges();
      });
    }, 60000);
  }

  ngOnDestroy() {
    if (this.refreshTimer) clearInterval(this.refreshTimer);
  }

  loadPieceTypes() {
    this.pieceService.getPieceTypes().subscribe({
      next: (types) => {
        this.pieceTypes = types || [];
        this.loadPieces();
      },
      error: () => this.loadPieces()
    });
  }

  loadPieces() {
    this.pieceService.getPieces().subscribe({
      next: async (data: any[]) => {
        this.pieces = (data || []).map(p => {
          const typeId = p.typeId ?? p.type_id ?? p.typeID ?? p.type_Id;
          const foundType = this.pieceTypes.find(t => t.id_type === typeId);
          return {
            ...p,
            showMenu: false,
            id: p.id ?? p.id_piece ?? p.id_Piece ?? p.Id_Piece,
            nom: p.nom ?? p.Nom,
            icon: p.icon ?? foundType?.icon ?? '',
            typeNom: p.typeNom ?? foundType?.nom ?? '',
            equipements: (p.equipements ?? p.Equipements ?? []).map((e: any) => ({
              ...e,
              etat: false // état par défaut OFF
            }))
          };
        });

        await this.loadEtatsEquipements();
        this.cd.detectChanges();
      },
      error: (err) => console.error('Erreur getPieces:', err)
    });
  }

  // ✅ Lit seulement les conditions AUTO créées par Hangfire
  async loadEtatsEquipements() {
    for (const piece of this.pieces) {
      for (const equip of piece.equipements) {
        const id = equip.id ?? equip.Id_Equipement ?? equip.id_equipement;
        try {
          await new Promise<void>((resolve) => {
            this.conditionService.getByEquipement(id).subscribe({
              next: (conditions: any[]) => {
                if (conditions && conditions.length > 0) {
                  // ✅ Filtrer seulement source = "auto" (Hangfire)
                  const autoConditions = conditions.filter(c => c.source === 'auto');

                  if (autoConditions.length > 0) {
                    // Trier par date et prendre la plus récente
                    const sorted = autoConditions.sort((a, b) =>
                      new Date(b.dateHeure).getTime() - new Date(a.dateHeure).getTime()
                    );
                    const derniere = sorted[0];
                    // ✅ true = ON (bleu), false = OFF (gris)
                    equip.etat = derniere.valeur === 'ON';
                  } else {
                    // Aucune condition auto → toggle gris par défaut
                    equip.etat = false;
                  }
                } else {
                  equip.etat = false;
                }
                resolve();
              },
              error: () => {
                equip.etat = false;
                resolve();
              }
            });
          });
        } catch {
          equip.etat = false;
        }
      }
    }
  }

  goToAddEquipement(pieceId: number) {
    this.router.navigate(['/equipement', pieceId]);
  }

  goToCondition(equip: any) {
    const nom = equip.nom?.toLowerCase() || '';
    const desc = equip.description?.toLowerCase() || '';
    let type = 'lampe';
    if (nom.includes('chauf') || desc.includes('chauf')) type = 'chauffage';
    else if (nom.includes('clim') || desc.includes('clim')) type = 'clime';
    else if (nom.includes('tv') || nom.includes('telev') || desc.includes('telev')) type = 'television';
    else if (nom.includes('lamp') || desc.includes('lamp')) type = 'lampe';

    this.router.navigate(['/condition'], {
      queryParams: { id: equip.id, nom: equip.nom, type: type }
    });
  }

  deletePiece(id: number) {
    if (confirm("Voulez-vous vraiment supprimer cette pièce ?")) {
      this.pieceService.deletePiece(id).subscribe(() => {
        this.loadPieces();
        this.cd.detectChanges();
      });
    }
  }

  deleteEquip(id: number) {
    if (confirm("Voulez-vous supprimer cet équipement ?")) {
      this.pieceService.deleteEquipement(id).subscribe(() => {
        this.loadPieces();
        this.cd.detectChanges();
      });
    }
  }

  duplicatePiece(id: number) {
    this.pieceService.duplicatePiece(id).subscribe({
      next: () => {
        this.loadPieces();
        this.cd.detectChanges();
      },
      error: (err) => console.error('Erreur duplication:', err)
    });
  }
}